package com.eacademics.server.services;

import com.eacademics.server.dto.AttendanceReconciliationResponse;
import com.eacademics.server.dto.AttendanceRecordResponse;
import com.eacademics.server.dto.AttendanceSessionResponse;
import com.eacademics.server.dto.ClassAttendanceReportResponse;
import com.eacademics.server.dto.CloseAttendanceSessionRequest;
import com.eacademics.server.dto.FacultyClassResponse;
import com.eacademics.server.dto.MarkAttendanceRequest;
import com.eacademics.server.dto.OverrideAttendanceRequest;
import com.eacademics.server.dto.RecordHeadcountRequest;
import com.eacademics.server.dto.RegenerateOtpRequest;
import com.eacademics.server.dto.SessionAttendanceSheetResponse;
import com.eacademics.server.dto.StartAttendanceSessionRequest;
import com.eacademics.server.dto.StudentAttendanceCalendarResponse;
import com.eacademics.server.dto.StudentSubjectAttendanceSummaryResponse;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.AttendanceRecord;
import com.eacademics.server.entity.AttendanceSession;
import com.eacademics.server.entity.ClassEnrollment;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Student;
import com.eacademics.server.entity.TimetableSlot;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.enums.AttendanceStatus;
import com.eacademics.server.enums.SessionType;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.exception.AttendanceSessionExpiredException;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.AttendanceRecordRepository;
import com.eacademics.server.repository.AttendanceSessionRepository;
import com.eacademics.server.repository.ClassEnrollmentRepository;
import com.eacademics.server.repository.FacultyClassRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AttendanceSessionService {

    public static final Duration DEFAULT_MAX_OPEN_DURATION = Duration.ofHours(5);

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final int OTP_BOUND = 1_000_000;
    private static final int OTP_SALT_BYTES = 16;
    private static final int MIN_OTP_VALIDITY_MINUTES = 5;
    private static final int MAX_OTP_VALIDITY_MINUTES = 10;
    private static final long MAX_FUTURE_CLOCK_SKEW_SECONDS = 60L;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final AttendanceOtpAttemptService otpAttemptService;
    private final FacultyClassRepository facultyClassRepository;
    private final ClassEnrollmentRepository enrollmentRepository;
    private final TimetableSlotService timetableSlotService;
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;
    private final AccountRepository accountRepository;
    private final AdminRepository adminRepository;

    private final byte[] otpHmacKeyBytes;
    private final int defaultOtpValidityMinutes;
    private final double defaultGeofenceLat;
    private final double defaultGeofenceLng;
    private final int defaultGeofenceRadiusMeters;
    private final double maxGpsAccuracyMeters;
    private final long maxGpsFixAgeSeconds;
    private final Duration maxOpenDuration;
    private final Clock clock;

    @Autowired
    public AttendanceSessionService(
            AttendanceSessionRepository sessionRepository,
            AttendanceRecordRepository recordRepository,
            AttendanceOtpAttemptService otpAttemptService,
            FacultyClassRepository facultyClassRepository,
            ClassEnrollmentRepository enrollmentRepository,
            TimetableSlotService timetableSlotService,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            AccountRepository accountRepository,
            AdminRepository adminRepository,
            @Value("${app.attendance.otp.hmac-secret}") String otpHmacSecret,
            @Value("${app.attendance.otp.default-validity-minutes:5}") int defaultOtpValidityMinutes,
            @Value("${app.attendance.geofence.default-lat:24.9225}") double defaultGeofenceLat,
            @Value("${app.attendance.geofence.default-lng:86.2225}") double defaultGeofenceLng,
            @Value("${app.attendance.geofence.default-radius-meters:250}") int defaultGeofenceRadiusMeters,
            @Value("${app.attendance.geofence.max-accuracy-meters:150.0}") double maxGpsAccuracyMeters,
            @Value("${app.attendance.geofence.max-fix-age-seconds:120}") long maxGpsFixAgeSeconds,
            @Value("${app.attendance.session.max-open-duration:5h}") Duration maxOpenDuration) {
        this(
                sessionRepository,
                recordRepository,
                otpAttemptService,
                facultyClassRepository,
                enrollmentRepository,
                timetableSlotService,
                studentRepository,
                facultyRepository,
                accountRepository,
                adminRepository,
                otpHmacSecret,
                defaultOtpValidityMinutes,
                defaultGeofenceLat,
                defaultGeofenceLng,
                defaultGeofenceRadiusMeters,
                maxGpsAccuracyMeters,
                maxGpsFixAgeSeconds,
                maxOpenDuration,
                Clock.systemUTC());
    }

    public AttendanceSessionService(
            AttendanceSessionRepository sessionRepository,
            AttendanceRecordRepository recordRepository,
            AttendanceOtpAttemptService otpAttemptService,
            FacultyClassRepository facultyClassRepository,
            ClassEnrollmentRepository enrollmentRepository,
            TimetableSlotService timetableSlotService,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            AccountRepository accountRepository,
            AdminRepository adminRepository,
            String otpHmacSecret,
            int defaultOtpValidityMinutes,
            double defaultGeofenceLat,
            double defaultGeofenceLng,
            int defaultGeofenceRadiusMeters,
            double maxGpsAccuracyMeters,
            long maxGpsFixAgeSeconds,
            Duration maxOpenDuration,
            Clock clock) {
        if (maxOpenDuration == null || maxOpenDuration.isZero() || maxOpenDuration.isNegative()) {
            throw new IllegalArgumentException("Max open session duration must be positive");
        }
        this.sessionRepository = sessionRepository;
        this.recordRepository = recordRepository;
        this.otpAttemptService = otpAttemptService;
        this.facultyClassRepository = facultyClassRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.timetableSlotService = timetableSlotService;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.accountRepository = accountRepository;
        this.adminRepository = adminRepository;
        this.otpHmacKeyBytes = otpHmacSecret.getBytes(StandardCharsets.UTF_8);
        this.defaultOtpValidityMinutes = defaultOtpValidityMinutes;
        this.defaultGeofenceLat = defaultGeofenceLat;
        this.defaultGeofenceLng = defaultGeofenceLng;
        this.defaultGeofenceRadiusMeters = defaultGeofenceRadiusMeters;
        this.maxGpsAccuracyMeters = maxGpsAccuracyMeters;
        this.maxGpsFixAgeSeconds = maxGpsFixAgeSeconds;
        this.maxOpenDuration = maxOpenDuration;
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }

    public AttendanceSessionService(
            AttendanceSessionRepository sessionRepository,
            AttendanceRecordRepository recordRepository,
            AttendanceOtpAttemptService otpAttemptService,
            FacultyClassRepository facultyClassRepository,
            ClassEnrollmentRepository enrollmentRepository,
            TimetableSlotService timetableSlotService,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            AccountRepository accountRepository,
            String otpHmacSecret,
            int defaultOtpValidityMinutes,
            double defaultGeofenceLat,
            double defaultGeofenceLng,
            int defaultGeofenceRadiusMeters,
            double maxGpsAccuracyMeters,
            long maxGpsFixAgeSeconds) {
        this(
                sessionRepository,
                recordRepository,
                otpAttemptService,
                facultyClassRepository,
                enrollmentRepository,
                timetableSlotService,
                studentRepository,
                facultyRepository,
                accountRepository,
                null,
                otpHmacSecret,
                defaultOtpValidityMinutes,
                defaultGeofenceLat,
                defaultGeofenceLng,
                defaultGeofenceRadiusMeters,
                maxGpsAccuracyMeters,
                maxGpsFixAgeSeconds,
                DEFAULT_MAX_OPEN_DURATION,
                Clock.systemUTC());
    }

    @Transactional
    public AttendanceSessionResponse startSession(StartAttendanceSessionRequest request) {
        return startSession(request, null);
    }

    @Transactional
    public AttendanceSessionResponse startSession(StartAttendanceSessionRequest request, UUID requesterUserId) {
        Objects.requireNonNull(request, "StartAttendanceSessionRequest is required");
        FacultyClass facultyClass = findActiveFacultyClass(request.facultyClassId());
        if (requesterUserId != null && !facultyClass.getFaculty().getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only start attendance sessions for your own classes");
        }

        Instant now = clock.instant();
        if (sessionRepository.existsByFacultyClassIdAndStatus(
                facultyClass.getId(), AttendanceSessionStatus.OPEN)) {
            List<AttendanceSession> existingOpen = sessionRepository.findByFacultyClassIdAndStatus(
                    facultyClass.getId(), AttendanceSessionStatus.OPEN);
            expireStaleSessions(existingOpen, now);
            boolean stillOpen = existingOpen.stream()
                    .anyMatch(s -> s.getStatus() == AttendanceSessionStatus.OPEN);
            if (stillOpen) {
                throw new DuplicateResourceException(
                        "An OPEN attendance session already exists for this class; close it before starting another");
            }
        }

        if (!request.scheduledEnd().isAfter(request.scheduledStart())) {
            throw new IllegalArgumentException("Scheduled end time must be after start time");
        }

        LocalDate sessionDate = request.sessionDate() != null ? request.sessionDate() : LocalDate.now(clock);
        boolean addToRoutine = Boolean.TRUE.equals(request.addToRoutine());
        if (addToRoutine && request.sessionType() != SessionType.REGULAR) {
            throw new IllegalArgumentException("Only REGULAR classes can be saved to the weekly routine");
        }

        TimetableSlot timetableSlot = null;
        if (addToRoutine) {
            timetableSlot = timetableSlotService.ensureSlotForSession(
                    facultyClass,
                    sessionDate.getDayOfWeek(),
                    request.scheduledStart(),
                    request.scheduledEnd(),
                    request.roomLabel());
        }

        int otpMinutes = resolveOtpValidityMinutes(request.otpValidityMinutes());
        double geofenceLat = request.geofenceLat() != null ? request.geofenceLat() : defaultGeofenceLat;
        double geofenceLng = request.geofenceLng() != null ? request.geofenceLng() : defaultGeofenceLng;
        int radiusMeters = request.geofenceRadiusMeters() != null
                ? request.geofenceRadiusMeters()
                : defaultGeofenceRadiusMeters;

        String rawOtp = generateSixDigitOtp();
        String otpHash = hashOtp(rawOtp);
        Instant expiresAt = now.plus(otpMinutes, ChronoUnit.MINUTES);

        AttendanceSession session = new AttendanceSession(
                facultyClass,
                timetableSlot,
                sessionDate,
                request.scheduledStart(),
                request.scheduledEnd(),
                request.sessionType(),
                request.roomLabel(),
                request.topicCovered(),
                request.physicalHeadcount(),
                otpHash,
                expiresAt,
                geofenceLat,
                geofenceLng,
                radiusMeters);

        AttendanceSession saved = sessionRepository.saveAndFlush(session);
        return AttendanceSessionResponse.withOtp(saved, rawOtp, maxOpenDuration);
    }

    @Transactional(noRollbackFor = AttendanceSessionExpiredException.class)
    public AttendanceSessionResponse regenerateOtp(Long sessionId, RegenerateOtpRequest request) {
        return regenerateOtp(sessionId, request, null);
    }

    @Transactional(noRollbackFor = AttendanceSessionExpiredException.class)
    public AttendanceSessionResponse regenerateOtp(
            Long sessionId,
            RegenerateOtpRequest request,
            UUID requesterUserId) {
        AttendanceSession session = findSessionOrThrow(sessionId);
        verifySessionOwnerIfCampus(session, requesterUserId, "regenerate OTP");
        Instant now = clock.instant();
        if (expireIfNeeded(session, now)) {
            throw new AttendanceSessionExpiredException(buildExpiredMessage());
        }
        int otpMinutes = resolveOtpValidityMinutes(
                request == null ? null : request.otpValidityMinutes());

        String rawOtp = generateSixDigitOtp();
        String otpHash = hashOtp(rawOtp);
        Instant expiresAt = now.plus(otpMinutes, ChronoUnit.MINUTES);

        session.regenerateOtp(otpHash, expiresAt);
        AttendanceSession saved = sessionRepository.saveAndFlush(session);
        return AttendanceSessionResponse.withOtp(saved, rawOtp, maxOpenDuration);
    }

    @Transactional
    public AttendanceSessionResponse recordHeadcount(Long sessionId, RecordHeadcountRequest request) {
        return recordHeadcount(sessionId, request, null);
    }

    @Transactional
    public AttendanceSessionResponse recordHeadcount(
            Long sessionId,
            RecordHeadcountRequest request,
            UUID requesterUserId) {
        Objects.requireNonNull(request, "RecordHeadcountRequest is required");
        if (requesterUserId != null
                && request.actorUserId() != null
                && !requesterUserId.equals(request.actorUserId())) {
            throw new AccessDeniedException("You cannot record headcount on behalf of another user");
        }
        AttendanceSession session = findSessionOrThrow(sessionId);
        if (session.getStatus() == AttendanceSessionStatus.CANCELLED) {
            throw new IllegalArgumentException("Cannot record headcount for a cancelled session");
        }
        expireIfNeeded(session, clock.instant());

        UUID effectiveActorId = requesterUserId != null ? requesterUserId : request.actorUserId();
        Account actor = findActiveAccount(effectiveActorId, "Actor");
        verifyFacultyOrAuthorizedCr(session, actor);

        session.setPhysicalHeadcount(request.physicalHeadcount());
        AttendanceSession saved = sessionRepository.saveAndFlush(session);
        return AttendanceSessionResponse.from(saved, maxOpenDuration);
    }

    @Transactional
    public AttendanceReconciliationResponse closeSession(Long sessionId, CloseAttendanceSessionRequest request) {
        return closeSession(sessionId, request, null);
    }

    @Transactional
    public AttendanceReconciliationResponse closeSession(
            Long sessionId,
            CloseAttendanceSessionRequest request,
            UUID requesterUserId) {
        if (requesterUserId != null
                && request != null
                && request.closedByUserId() != null
                && !requesterUserId.equals(request.closedByUserId())) {
            throw new AccessDeniedException("You cannot close a session on behalf of another user");
        }
        AttendanceSession session = findSessionOrThrow(sessionId);
        verifySessionOwnerIfCampus(session, requesterUserId, "close sessions");
        if (request != null && request.physicalHeadcount() != null) {
            session.setPhysicalHeadcount(request.physicalHeadcount());
        }

        Instant now = clock.instant();
        session.close(now);

        if (request != null && Boolean.TRUE.equals(request.markEnrolledAbsent())) {
            UUID closingActorId = requesterUserId != null ? requesterUserId : request.closedByUserId();
            Account actor = resolveClosingActor(session, closingActorId);
            List<ClassEnrollment> enrollments = enrollmentRepository.findByFacultyClassIdWithDetails(
                    session.getFacultyClass().getId());
            Set<Long> markedStudentIds = recordRepository.findBySessionIdWithDetails(sessionId).stream()
                    .map(ar -> ar.getStudent().getId())
                    .collect(Collectors.toSet());

            for (ClassEnrollment enrollment : enrollments) {
                Student student = enrollment.getStudent();
                if (student.isActive() && !markedStudentIds.contains(student.getId())) {
                    AttendanceRecord absent = AttendanceRecord.createByFacultyAction(
                            session,
                            student,
                            AttendanceStatus.ABSENT,
                            actor,
                            "Marked absent when session closed",
                            now);
                    recordRepository.save(absent);
                }
            }
        }

        sessionRepository.saveAndFlush(session);
        return buildReconciliation(session);
    }

    @Transactional
    public AttendanceSessionResponse cancelSession(Long sessionId) {
        return cancelSession(sessionId, null);
    }

    @Transactional
    public AttendanceSessionResponse cancelSession(Long sessionId, UUID requesterUserId) {
        AttendanceSession session = findSessionOrThrow(sessionId);
        verifySessionOwnerIfCampus(session, requesterUserId, "cancel sessions");
        session.cancel(clock.instant());
        AttendanceSession saved = sessionRepository.saveAndFlush(session);
        return AttendanceSessionResponse.from(saved, maxOpenDuration);
    }

    @Transactional(noRollbackFor = AttendanceSessionExpiredException.class)
    public AttendanceRecordResponse markAttendance(Long sessionId, MarkAttendanceRequest request) {
        Objects.requireNonNull(request, "MarkAttendanceRequest is required");
        AttendanceSession session = findSessionOrThrow(sessionId);
        Instant now = clock.instant();
        if (expireIfNeeded(session, now)) {
            throw new AttendanceSessionExpiredException(buildExpiredMessage());
        }
        if (session.getStatus() != AttendanceSessionStatus.OPEN) {
            throw new IllegalArgumentException("Attendance session is not open");
        }

        Student student = findActiveStudentByUserId(request.studentUserId());
        if (student.getVerificationStatus() == StudentVerificationStatus.REJECTED) {
            throw new IllegalArgumentException(
                    "Rejected student enrollment cannot mark attendance; update details and seek faculty verification");
        }
        validateStudentClassEligibility(session.getFacultyClass(), student);

        if (recordRepository.existsBySessionIdAndStudentId(sessionId, student.getId())) {
            throw new DuplicateResourceException("Attendance has already been recorded for this session");
        }

        if (now.isAfter(session.getOtpExpiresAt())) {
            throw new IllegalArgumentException("Attendance OTP has expired; ask faculty to regenerate OTP");
        }

        short priorFailedAttempts = otpAttemptService.getFailedAttemptCount(sessionId, student.getId());
        if (priorFailedAttempts >= otpAttemptService.getMaxAttempts()) {
            throw new IllegalArgumentException(
                    "Maximum OTP attempts (" + otpAttemptService.getMaxAttempts()
                            + ") exceeded for this session; contact faculty for manual override");
        }

        if (!verifyOtp(request.otp().trim(), session.getOtpHash())) {
            short updatedAttempts = otpAttemptService.recordFailedAttempt(sessionId, student.getId(), now);
            throw new IllegalArgumentException(
                    "Invalid attendance OTP (" + updatedAttempts + "/"
                            + otpAttemptService.getMaxAttempts() + " attempts used)");
        }

        boolean allowUnverifiedLocation = Boolean.TRUE.equals(request.allowUnverifiedLocation());
        boolean gpsVerified;
        Double submittedLat = null;
        Double submittedLng = null;
        Double submittedAccuracy = null;
        Double roundedDistanceMeters = null;
        String reviewNote = null;

        if (!allowUnverifiedLocation) {
            validateGpsSignal(request.latitude(), request.longitude(),
                    request.gpsAccuracyMeters(), request.locationCapturedAt(), now);

            double distanceMeters = calculateDistanceMeters(
                    request.latitude(),
                    request.longitude(),
                    session.getGeofenceLat(),
                    session.getGeofenceLng());

            if (distanceMeters > session.getGeofenceRadiusMeters()) {
                throw new IllegalArgumentException(
                        "Location is outside campus attendance zone (" + Math.round(distanceMeters)
                                + "m away; allowed " + session.getGeofenceRadiusMeters()
                                + "m). Ask faculty for manual override if you are physically present.");
            }
            gpsVerified = true;
            submittedLat = request.latitude();
            submittedLng = request.longitude();
            submittedAccuracy = request.gpsAccuracyMeters();
            roundedDistanceMeters = roundTwoDecimals(distanceMeters);
        } else {
            gpsVerified = false;
            if (isValidCoordinatePair(request.latitude(), request.longitude())) {
                submittedLat = request.latitude();
                submittedLng = request.longitude();
                if (request.gpsAccuracyMeters() != null
                        && Double.isFinite(request.gpsAccuracyMeters())
                        && request.gpsAccuracyMeters() > 0.0) {
                    submittedAccuracy = request.gpsAccuracyMeters();
                }
                double distanceMeters = calculateDistanceMeters(
                        request.latitude(),
                        request.longitude(),
                        session.getGeofenceLat(),
                        session.getGeofenceLng());
                roundedDistanceMeters = roundTwoDecimals(distanceMeters);
            }
            reviewNote = buildUnverifiedLocationNote(request.locationFailureReason());
        }

        AttendanceStatus targetStatus = !gpsVerified
                ? AttendanceStatus.PENDING_VERIFICATION
                : (student.getVerificationStatus() == StudentVerificationStatus.VERIFIED
                        ? AttendanceStatus.PRESENT
                        : AttendanceStatus.PENDING_VERIFICATION);

        short totalAttemptsUsed = (short) Math.min(Short.MAX_VALUE, priorFailedAttempts + 1);
        AttendanceRecord record = AttendanceRecord.createVerifiedSubmission(
                session,
                student,
                targetStatus,
                submittedLat,
                submittedLng,
                submittedAccuracy,
                roundedDistanceMeters,
                gpsVerified,
                true,
                totalAttemptsUsed,
                now,
                reviewNote);

        AttendanceRecord saved = recordRepository.saveAndFlush(record);
        return AttendanceRecordResponse.from(saved);
    }

    @Transactional
    public AttendanceRecordResponse overrideAttendance(Long sessionId, OverrideAttendanceRequest request) {
        return overrideAttendance(sessionId, request, null);
    }

    @Transactional
    public AttendanceRecordResponse overrideAttendance(
            Long sessionId,
            OverrideAttendanceRequest request,
            UUID actorAdminId) {
        return overrideAttendance(sessionId, request, actorAdminId, null);
    }

    @Transactional
    public AttendanceRecordResponse overrideAttendance(
            Long sessionId,
            OverrideAttendanceRequest request,
            UUID actorAdminId,
            UUID requesterUserId) {
        Objects.requireNonNull(request, "OverrideAttendanceRequest is required");
        if (actorAdminId == null
                && requesterUserId != null
                && request.actorUserId() != null
                && !requesterUserId.equals(request.actorUserId())) {
            throw new AccessDeniedException("You cannot override attendance on behalf of another user");
        }
        AttendanceSession session = findSessionOrThrow(sessionId);
        if (session.getStatus() == AttendanceSessionStatus.CANCELLED) {
            throw new IllegalArgumentException("Cannot override attendance on a cancelled session");
        }

        Instant now = clock.instant();
        expireIfNeeded(session, now);

        if (request.studentId() <= 0) {
            throw new IllegalArgumentException("Student id must be a positive number");
        }
        Student student = studentRepository.findByIdWithDetails(request.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + request.studentId()));
        if (!student.isActive()) {
            throw new IllegalArgumentException("Student profile is not active");
        }
        validateStudentClassEligibility(session.getFacultyClass(), student);

        AttendanceRecord record;
        if (actorAdminId != null) {
            Admin actorAdmin = findActiveAdmin(actorAdminId);
            record = recordRepository.findBySessionIdAndStudentIdWithDetails(sessionId, student.getId())
                    .map(existing -> {
                        existing.applyAdminAction(request.status(), actorAdmin, request.reason(), now);
                        return existing;
                    })
                    .orElseGet(() -> AttendanceRecord.createByAdminAction(
                            session, student, request.status(), actorAdmin, request.reason(), now));
        } else {
            UUID effectiveActorId = requesterUserId != null ? requesterUserId : request.actorUserId();
            if (effectiveActorId == null) {
                throw new IllegalArgumentException("Actor user id is required");
            }
            Account actor = findActiveAccount(effectiveActorId, "Actor");
            verifyOverrideAuthority(session, actor);
            record = recordRepository.findBySessionIdAndStudentIdWithDetails(sessionId, student.getId())
                    .map(existing -> {
                        existing.applyFacultyAction(request.status(), actor, request.reason(), now);
                        return existing;
                    })
                    .orElseGet(() -> AttendanceRecord.createByFacultyAction(
                            session, student, request.status(), actor, request.reason(), now));
        }

        AttendanceRecord saved = recordRepository.saveAndFlush(record);
        AttendanceRecord reloaded = recordRepository.findByIdWithDetails(saved.getId()).orElse(saved);
        return AttendanceRecordResponse.from(reloaded);
    }

    @Transactional
    public List<AttendanceSessionResponse> getAllSessions(
            Long facultyClassId,
            Long facultyId,
            AttendanceSessionStatus status,
            LocalDate fromDate,
            LocalDate toDate) {
        return getAllSessions(facultyClassId, facultyId, status, fromDate, toDate, null);
    }

    @Transactional
    public List<AttendanceSessionResponse> getAllSessions(
            Long facultyClassId,
            Long facultyId,
            AttendanceSessionStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            UUID requesterUserId) {
        Long scopedFacultyId = resolveScopedFacultyId(facultyClassId, facultyId, requesterUserId);
        List<AttendanceSession> sessions = loadSessionsScoped(facultyClassId, scopedFacultyId);
        expireStaleSessions(sessions, clock.instant());
        return sessions.stream()
                .filter(s -> status == null || s.getStatus() == status)
                .filter(s -> fromDate == null || !s.getSessionDate().isBefore(fromDate))
                .filter(s -> toDate == null || !s.getSessionDate().isAfter(toDate))
                .map(s -> AttendanceSessionResponse.from(s, maxOpenDuration))
                .toList();
    }

    @Transactional
    public AttendanceSessionResponse getSession(Long id) {
        return getSession(id, null);
    }

    @Transactional
    public AttendanceSessionResponse getSession(Long id, UUID requesterUserId) {
        AttendanceSession session = findSessionOrThrow(id);
        verifySessionOwnerIfCampus(session, requesterUserId, "view attendance sessions");
        expireIfNeeded(session, clock.instant());
        return AttendanceSessionResponse.from(session, maxOpenDuration);
    }

    @Transactional
    public List<AttendanceSessionResponse> getOpenSessionsForStudent(UUID studentUserId) {
        Student student = findActiveStudentByUserId(studentUserId);
        if (student.getVerificationStatus() == StudentVerificationStatus.REJECTED) {
            return List.of();
        }
        List<AttendanceSession> openSessions = sessionRepository.findOpenSessionsForStudent(
                student.getId(),
                student.getDepartment().getId(),
                student.getSemester().getId(),
                student.getBatchLabel());
        expireStaleSessions(openSessions, clock.instant());
        return openSessions.stream()
                .filter(s -> s.getStatus() == AttendanceSessionStatus.OPEN)
                .map(s -> AttendanceSessionResponse.from(s, maxOpenDuration))
                .toList();
    }

    @Transactional
    public List<AttendanceRecordResponse> getSessionRecords(Long sessionId) {
        return getSessionRecords(sessionId, null);
    }

    @Transactional
    public List<AttendanceRecordResponse> getSessionRecords(Long sessionId, UUID requesterUserId) {
        AttendanceSession session = findSessionOrThrow(sessionId);
        FacultyClass fc = session.getFacultyClass();
        if (requesterUserId != null && !fc.getFaculty().getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only view attendance records for your own classes");
        }
        expireIfNeeded(session, clock.instant());
        return recordRepository.findBySessionIdWithDetails(sessionId).stream()
                .map(AttendanceRecordResponse::from)
                .toList();
    }

    @Transactional
    public SessionAttendanceSheetResponse getSessionSheet(Long sessionId) {
        return getSessionSheet(sessionId, null);
    }

    @Transactional
    public SessionAttendanceSheetResponse getSessionSheet(Long sessionId, UUID requesterUserId) {
        AttendanceSession session = findSessionOrThrow(sessionId);
        FacultyClass fc = session.getFacultyClass();
        if (requesterUserId != null && !fc.getFaculty().getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only view attendance sheets for your own classes");
        }
        expireIfNeeded(session, clock.instant());

        List<AttendanceRecord> records = recordRepository.findBySessionIdWithDetails(sessionId);
        Map<Long, AttendanceRecord> recordByStudentId = new LinkedHashMap<>();
        for (AttendanceRecord record : records) {
            recordByStudentId.put(record.getStudent().getId(), record);
        }

        List<SessionAttendanceSheetResponse.StudentEntry> presentStudents = new ArrayList<>();
        List<SessionAttendanceSheetResponse.StudentEntry> absentStudents = new ArrayList<>();
        long presentCount = 0;
        long pendingCount = 0;
        long absentCount = 0;
        long notMarkedCount = 0;

        List<Student> orderedRoster = resolveClassRoster(fc, records);

        for (Student student : orderedRoster) {
            AttendanceRecord record = recordByStudentId.get(student.getId());
            if (record != null && record.getStatus() != AttendanceStatus.ABSENT) {
                if (record.getStatus() == AttendanceStatus.PENDING_VERIFICATION) {
                    pendingCount++;
                } else {
                    presentCount++;
                }
                presentStudents.add(toSheetEntry(student, record));
            } else {
                if (record != null) {
                    absentCount++;
                } else {
                    notMarkedCount++;
                }
                absentStudents.add(toSheetEntry(student, record));
            }
        }

        return new SessionAttendanceSheetResponse(
                AttendanceSessionResponse.from(session, maxOpenDuration),
                presentCount,
                pendingCount,
                absentCount,
                notMarkedCount,
                orderedRoster.size(),
                presentStudents,
                absentStudents);
    }

    private static SessionAttendanceSheetResponse.StudentEntry toSheetEntry(
            Student student, AttendanceRecord record) {
        return new SessionAttendanceSheetResponse.StudentEntry(
                student.getId(),
                student.getUser().getId(),
                student.getUser().getDisplayName(),
                student.getRollNumber(),
                student.getRegistrationNumber(),
                student.getBatchLabel(),
                student.getDepartment().getCode(),
                student.getVerificationStatus(),
                record == null ? null : record.getStatus(),
                record != null,
                record == null ? null : record.getDistanceFromCampusMeters(),
                record != null && record.isGpsVerified(),
                record != null && record.isOtpVerified(),
                record == null ? null : record.getMarkedAt(),
                record == null ? null : record.getOverrideReason());
    }

    @Transactional
    public AttendanceReconciliationResponse getReconciliation(Long sessionId) {
        return getReconciliation(sessionId, null);
    }

    @Transactional
    public AttendanceReconciliationResponse getReconciliation(Long sessionId, UUID requesterUserId) {
        AttendanceSession session = findSessionOrThrow(sessionId);
        verifySessionOwnerIfCampus(session, requesterUserId, "view reconciliation");
        expireIfNeeded(session, clock.instant());
        return buildReconciliation(session);
    }

    @Transactional
    public int closeExpiredOpenSessions() {
        Instant now = clock.instant();
        Instant cutoff = now.minus(maxOpenDuration);
        List<AttendanceSession> expired = sessionRepository.findByStatusAndCreatedAtLessThanEqual(
                AttendanceSessionStatus.OPEN, cutoff);
        return expireStaleSessions(expired, now);
    }

    public Duration getMaxOpenDuration() {
        return maxOpenDuration;
    }

    public boolean isSessionExpired(AttendanceSession session, Instant now) {
        if (session == null || session.getStatus() != AttendanceSessionStatus.OPEN) {
            return false;
        }
        Instant createdAt = session.getCreatedAt();
        if (createdAt == null) {
            return false;
        }
        return !now.isBefore(createdAt.plus(maxOpenDuration));
    }

    private Instant effectiveAutoCloseAt(AttendanceSession session, Instant now) {
        Instant deadline = session.getCreatedAt().plus(maxOpenDuration);
        return deadline.isAfter(now) ? now : deadline;
    }

    private boolean expireIfNeeded(AttendanceSession session, Instant now) {
        if (!isSessionExpired(session, now)) {
            return false;
        }
        session.close(effectiveAutoCloseAt(session, now));
        sessionRepository.saveAndFlush(session);
        return true;
    }

    private int expireStaleSessions(List<AttendanceSession> sessions, Instant now) {
        int closedCount = 0;
        for (AttendanceSession session : sessions) {
            if (expireIfNeeded(session, now)) {
                closedCount++;
            }
        }
        return closedCount;
    }

    private String buildExpiredMessage() {
        long totalMinutes = maxOpenDuration.toMinutes();
        String limitLabel;
        if (totalMinutes > 0 && totalMinutes % 60 == 0) {
            long hours = totalMinutes / 60;
            limitLabel = hours + "-hour";
        } else if (totalMinutes > 0) {
            limitLabel = totalMinutes + "-minute";
        } else {
            limitLabel = maxOpenDuration.toSeconds() + "-second";
        }
        return "Attendance session auto-closed after exceeding the " + limitLabel + " open limit";
    }

    @Transactional
    public List<AttendanceRecordResponse> getStudentHistory(UUID studentUserId) {
        Student student = findActiveStudentByUserId(studentUserId);
        List<StudentTimelineEntry> entries = loadMergedStudentTimeline(student);
        return entries.stream()
                .filter(entry -> entry.record() != null || entry.session().getStatus() == AttendanceSessionStatus.CLOSED)
                .map(entry -> entry.record() != null
                        ? AttendanceRecordResponse.from(entry.record())
                        : AttendanceRecordResponse.missedClosedSession(entry.session(), student))
                .toList();
    }

    @Transactional
    public List<StudentSubjectAttendanceSummaryResponse> getStudentSubjectSummaries(UUID studentUserId) {
        Student student = findActiveStudentByUserId(studentUserId);
        List<StudentTimelineEntry> entries = loadMergedStudentTimeline(student);

        Map<Long, List<StudentTimelineEntry>> byClass = entries.stream()
                .filter(entry -> entry.record() != null || entry.session().getStatus() == AttendanceSessionStatus.CLOSED)
                .collect(Collectors.groupingBy(
                        entry -> entry.session().getFacultyClass().getId(),
                        LinkedHashMap::new,
                        Collectors.toList()));

        return byClass.values().stream()
                .map(classEntries -> {
                    FacultyClass fc = classEntries.getFirst().session().getFacultyClass();
                    long present = 0;
                    long pending = 0;
                    long manual = 0;
                    long absent = 0;
                    for (StudentTimelineEntry entry : classEntries) {
                        String state = entry.state();
                        if ("PRESENT".equals(state)) {
                            present++;
                        } else if ("MANUAL_OVERRIDE".equals(state)) {
                            manual++;
                        } else if ("PENDING_VERIFICATION".equals(state)) {
                            pending++;
                        } else if ("ABSENT".equals(state)) {
                            absent++;
                        }
                    }
                    long total = present + manual + pending + absent;
                    double pct = total == 0 ? 0.0 : roundTwoDecimals(((present + manual) * 100.0) / total);

                    return new StudentSubjectAttendanceSummaryResponse(
                            fc.getId(),
                            fc.getSubjectName(),
                            fc.getSubjectCode(),
                            fc.getSubjectType(),
                            total,
                            present,
                            pending,
                            manual,
                            absent,
                            pct);
                })
                .sorted(Comparator.comparing(StudentSubjectAttendanceSummaryResponse::subjectName))
                .toList();
    }

    @Transactional
    public StudentAttendanceCalendarResponse getStudentAttendanceCalendar(
            UUID studentUserId,
            Long facultyClassId,
            LocalDate fromDate,
            LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        Student student = findActiveStudentByUserId(studentUserId);
        List<StudentTimelineEntry> allEntries = loadMergedStudentTimeline(student);

        Map<Long, StudentAttendanceCalendarResponse.SubjectFilterOption> subjectOptions = new LinkedHashMap<>();
        for (StudentTimelineEntry entry : allEntries) {
            FacultyClass fc = entry.session().getFacultyClass();
            subjectOptions.putIfAbsent(
                    fc.getId(),
                    new StudentAttendanceCalendarResponse.SubjectFilterOption(
                            fc.getId(), fc.getSubjectName(), fc.getSubjectCode(), fc.getSubjectType()));
        }

        List<StudentTimelineEntry> filtered = allEntries.stream()
                .filter(entry -> facultyClassId == null
                        || entry.session().getFacultyClass().getId().equals(facultyClassId))
                .filter(entry -> fromDate == null || !entry.session().getSessionDate().isBefore(fromDate))
                .filter(entry -> toDate == null || !entry.session().getSessionDate().isAfter(toDate))
                .toList();

        int totalClasses = 0;
        int attendedCount = 0;
        int pendingCount = 0;
        int absentCount = 0;

        Map<LocalDate, List<StudentTimelineEntry>> byDate = new LinkedHashMap<>();
        for (StudentTimelineEntry entry : filtered) {
            String state = entry.state();
            if (!"LIVE".equals(state)) {
                totalClasses++;
                if ("PRESENT".equals(state) || "MANUAL_OVERRIDE".equals(state)) {
                    attendedCount++;
                } else if ("PENDING_VERIFICATION".equals(state)) {
                    pendingCount++;
                } else if ("ABSENT".equals(state)) {
                    absentCount++;
                }
            }
            byDate.computeIfAbsent(entry.session().getSessionDate(), ignored -> new ArrayList<>()).add(entry);
        }

        List<StudentAttendanceCalendarResponse.DayEntry> days = byDate.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(bucket -> toStudentDayEntry(bucket.getKey(), bucket.getValue()))
                .toList();

        double pct = totalClasses == 0 ? 0.0 : roundTwoDecimals((attendedCount * 100.0) / totalClasses);
        List<StudentAttendanceCalendarResponse.SubjectFilterOption> sortedSubjects = subjectOptions.values().stream()
                .sorted(Comparator.comparing(StudentAttendanceCalendarResponse.SubjectFilterOption::subjectName))
                .toList();

        return new StudentAttendanceCalendarResponse(
                studentUserId,
                facultyClassId,
                fromDate,
                toDate,
                totalClasses,
                attendedCount,
                pendingCount,
                absentCount,
                pct,
                sortedSubjects,
                days);
    }

    @Transactional
    public ClassAttendanceReportResponse getClassAttendanceReport(
            Long facultyClassId,
            UUID requesterUserId,
            LocalDate fromDate,
            LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        FacultyClass fc = loadClassWithOwnerCheck(facultyClassId, requesterUserId);

        List<AttendanceSession> allClassSessions = sessionRepository.findByFacultyClassIdWithDetails(facultyClassId);
        expireStaleSessions(allClassSessions, clock.instant());

        List<AttendanceSession> sessionsInRange = allClassSessions.stream()
                .filter(s -> s.getStatus() != AttendanceSessionStatus.CANCELLED)
                .filter(s -> fromDate == null || !s.getSessionDate().isBefore(fromDate))
                .filter(s -> toDate == null || !s.getSessionDate().isAfter(toDate))
                .sorted(Comparator
                        .comparing(AttendanceSession::getSessionDate)
                        .thenComparing(AttendanceSession::getScheduledStart)
                        .thenComparing(AttendanceSession::getId))
                .toList();

        List<AttendanceRecord> allClassRecords = recordRepository.findForReportByFacultyClassId(facultyClassId);
        List<Student> roster = resolveClassRoster(fc, allClassRecords).stream()
                .sorted(AttendanceSessionService::compareStudentsByRegistration)
                .toList();

        Map<Long, Map<Long, AttendanceRecord>> recordsBySessionAndStudent = new LinkedHashMap<>();
        for (AttendanceRecord r : allClassRecords) {
            recordsBySessionAndStudent
                    .computeIfAbsent(r.getSession().getId(), ignored -> new LinkedHashMap<>())
                    .put(r.getStudent().getId(), r);
        }

        List<ClassAttendanceReportResponse.SessionColumn> sessionColumns = new ArrayList<>();
        int closedCount = 0;
        int openCount = 0;
        for (AttendanceSession session : sessionsInRange) {
            if (session.getStatus() == AttendanceSessionStatus.OPEN) {
                openCount++;
            } else if (session.getStatus() == AttendanceSessionStatus.CLOSED) {
                closedCount++;
            }
            Map<Long, AttendanceRecord> byStudent = recordsBySessionAndStudent.getOrDefault(session.getId(), Map.of());
            int attended = 0;
            int pending = 0;
            int absent = 0;
            for (Student student : roster) {
                String state = resolveSessionStudentState(session, byStudent.get(student.getId()));
                if ("PRESENT".equals(state) || "MANUAL_OVERRIDE".equals(state)) {
                    attended++;
                } else if ("PENDING_VERIFICATION".equals(state)) {
                    pending++;
                } else if ("ABSENT".equals(state)) {
                    absent++;
                }
            }
            int rosterSize = roster.size();
            double sessionPct = rosterSize == 0 ? 0.0 : roundTwoDecimals((attended * 100.0) / rosterSize);
            sessionColumns.add(new ClassAttendanceReportResponse.SessionColumn(
                    session.getId(),
                    session.getSessionDate(),
                    session.getScheduledStart(),
                    session.getScheduledEnd(),
                    session.getSessionType(),
                    session.getRoomLabel(),
                    session.getTopicCovered(),
                    session.getStatus(),
                    rosterSize,
                    attended,
                    pending,
                    absent,
                    sessionPct));
        }

        Map<LocalDate, List<ClassAttendanceReportResponse.SessionColumn>> closedColumnsByDate = new LinkedHashMap<>();
        for (ClassAttendanceReportResponse.SessionColumn col : sessionColumns) {
            if (col.status() == AttendanceSessionStatus.CLOSED) {
                closedColumnsByDate.computeIfAbsent(col.sessionDate(), ignored -> new ArrayList<>()).add(col);
            }
        }

        List<ClassAttendanceReportResponse.DailySummary> dailySummaries = new ArrayList<>();
        for (Map.Entry<LocalDate, List<ClassAttendanceReportResponse.SessionColumn>> entry : closedColumnsByDate.entrySet()) {
            List<ClassAttendanceReportResponse.SessionColumn> dayCols = entry.getValue();
            int daySlots = dayCols.stream().mapToInt(ClassAttendanceReportResponse.SessionColumn::totalStudents).sum();
            int dayAttended = dayCols.stream().mapToInt(ClassAttendanceReportResponse.SessionColumn::attendedCount).sum();
            int dayAbsent = dayCols.stream().mapToInt(ClassAttendanceReportResponse.SessionColumn::absentCount).sum();
            int dayPending = dayCols.stream().mapToInt(ClassAttendanceReportResponse.SessionColumn::pendingCount).sum();
            double dayPct = daySlots == 0 ? 0.0 : roundTwoDecimals((dayAttended * 100.0) / daySlots);
            dailySummaries.add(new ClassAttendanceReportResponse.DailySummary(
                    entry.getKey(),
                    dayCols.size(),
                    daySlots,
                    dayAttended,
                    dayAbsent,
                    dayPending,
                    dayPct,
                    dayCols));
        }

        List<ClassAttendanceReportResponse.StudentRow> studentRows = new ArrayList<>();
        long aggregateConductedSlots = 0;
        long aggregateAttended = 0;
        int belowThresholdCount = 0;

        for (Student student : roster) {
            int studentTotalClasses = 0;
            int attended = 0;
            int present = 0;
            int manual = 0;
            int pending = 0;
            int absent = 0;
            List<ClassAttendanceReportResponse.StudentMark> marks = new ArrayList<>();

            for (AttendanceSession session : sessionsInRange) {
                AttendanceRecord rec = recordsBySessionAndStudent
                        .getOrDefault(session.getId(), Map.of())
                        .get(student.getId());
                String state = resolveSessionStudentState(session, rec);
                if (!"LIVE".equals(state)) {
                    studentTotalClasses++;
                    if ("PRESENT".equals(state)) {
                        present++;
                        attended++;
                    } else if ("MANUAL_OVERRIDE".equals(state)) {
                        manual++;
                        attended++;
                    } else if ("PENDING_VERIFICATION".equals(state)) {
                        pending++;
                    } else if ("ABSENT".equals(state)) {
                        absent++;
                    }
                }
                marks.add(new ClassAttendanceReportResponse.StudentMark(
                        session.getId(),
                        session.getSessionDate(),
                        session.getScheduledStart(),
                        session.getScheduledEnd(),
                        session.getSessionType(),
                        session.getRoomLabel(),
                        session.getTopicCovered(),
                        session.getStatus(),
                        state,
                        rec != null,
                        rec != null ? rec.getMarkedAt() : null,
                        rec != null ? rec.getOverrideReason() : null));
            }

            aggregateConductedSlots += studentTotalClasses;
            aggregateAttended += attended;
            double studentPct = studentTotalClasses == 0
                    ? 0.0
                    : roundTwoDecimals((attended * 100.0) / studentTotalClasses);
            boolean below75 = studentTotalClasses > 0 && studentPct < 75.0;
            if (below75) {
                belowThresholdCount++;
            }

            studentRows.add(new ClassAttendanceReportResponse.StudentRow(
                    student.getId(),
                    student.getUser().getId(),
                    student.getUser().getDisplayName(),
                    student.getRollNumber(),
                    student.getRegistrationNumber(),
                    student.getDepartment().getCode(),
                    student.getDepartment().getName(),
                    student.getBatchLabel(),
                    student.getVerificationStatus(),
                    studentTotalClasses,
                    attended,
                    present,
                    manual,
                    pending,
                    absent,
                    studentPct,
                    below75,
                    marks));
        }

        double averagePct = aggregateConductedSlots == 0
                ? 0.0
                : roundTwoDecimals((aggregateAttended * 100.0) / aggregateConductedSlots);

        return new ClassAttendanceReportResponse(
                FacultyClassResponse.from(fc),
                fromDate,
                toDate,
                closedCount,
                openCount,
                roster.size(),
                averagePct,
                belowThresholdCount,
                sessionColumns,
                dailySummaries,
                studentRows);
    }

    @Transactional
    public String exportClassAttendanceReportCsv(
            Long facultyClassId,
            UUID requesterUserId,
            LocalDate fromDate,
            LocalDate toDate) {
        ClassAttendanceReportResponse report = getClassAttendanceReport(
                facultyClassId, requesterUserId, fromDate, toDate);
        FacultyClassResponse fc = report.facultyClass();
        String branches = fc.allowedDepartments().stream()
                .map(d -> d.name() != null ? d.name() : d.code())
                .collect(Collectors.joining(", "));
        String subjectTitle = fc.subjectCode() != null && !fc.subjectCode().isBlank()
                ? fc.subjectName() + " (" + fc.subjectCode() + ")"
                : fc.subjectName();
        String dateRangeLabel = (fromDate != null || toDate != null)
                ? (fromDate != null ? fromDate.toString() : "Start") + " to " + (toDate != null ? toDate.toString() : "Today")
                : "All Dates";

        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");
        StringBuilder csv = new StringBuilder();
        csv.append('\uFEFF');

        csv.append(String.join(",",
                csvCell("e-Academics Class Attendance Report"))).append("\r\n");
        csv.append(String.join(",",
                csvCell("Subject"), csvCell(subjectTitle),
                csvCell("Type"), csvCell(fc.subjectType()),
                csvCell("Semester"), csvCell(fc.semesterName()),
                csvCell("Batch"), csvCell(fc.batchLabel() != null ? fc.batchLabel() : "All Batches"),
                csvCell("Target Branches"), csvCell(branches),
                csvCell("Faculty"), csvCell(fc.facultyDisplayName()))).append("\r\n");
        csv.append(String.join(",",
                csvCell("Date Range"), csvCell(dateRangeLabel),
                csvCell("Total Classes Conducted"), csvCell(report.totalClasses()),
                csvCell("Eligible Students"), csvCell(report.eligibleStudentsCount()),
                csvCell("Overall Present %"), csvCell(formatPercentCell(report.averageAttendancePercentage())),
                csvCell("Students Below 75%"), csvCell(report.belowThresholdCount()))).append("\r\n");
        csv.append("\r\n");

        csv.append(csvCell("STUDENT-WISE ATTENDANCE & DATE-WISE REGISTER")).append("\r\n");
        List<String> studentHeader = new ArrayList<>(List.of(
                "Registration Number",
                "Student Name",
                "Department",
                "Total Classes",
                "Attended",
                "Absent",
                "Pending",
                "Present %"));
        for (ClassAttendanceReportResponse.SessionColumn col : report.sessions()) {
            String modeShort = col.sessionType() == SessionType.REGULAR ? "Regular" : "Extra";
            studentHeader.add(csvCell(col.sessionDate() + " " + col.scheduledStart().format(timeFmt) + " (" + modeShort + ")"));
        }
        csv.append(String.join(",", studentHeader)).append("\r\n");

        long totalStudentSlots = 0;
        long totalStudentAttended = 0;
        long totalStudentAbsent = 0;
        long totalStudentPending = 0;

        for (ClassAttendanceReportResponse.StudentRow row : report.students()) {
            totalStudentSlots += row.totalClasses();
            totalStudentAttended += row.attendedCount();
            totalStudentAbsent += row.absentCount();
            totalStudentPending += row.pendingVerificationCount();

            List<String> cells = new ArrayList<>();
            cells.add(csvCell(row.registrationNumber()));
            cells.add(csvCell(row.displayName()));
            cells.add(csvCell(row.departmentCode()));
            cells.add(csvCell(row.totalClasses()));
            cells.add(csvCell(row.attendedCount()));
            cells.add(csvCell(row.absentCount()));
            cells.add(csvCell(row.pendingVerificationCount()));
            cells.add(csvCell(formatPercentCell(row.attendancePercentage())));
            for (ClassAttendanceReportResponse.StudentMark mark : row.marks()) {
                cells.add(csvCell(formatCsvMarkState(mark.state())));
            }
            csv.append(String.join(",", cells)).append("\r\n");
        }

        double aggregatePct = totalStudentSlots == 0
                ? 0.0
                : roundTwoDecimals((totalStudentAttended * 100.0) / totalStudentSlots);

        List<String> totalAttendedRow = new ArrayList<>(List.of(
                csvCell("TOTAL ATTENDED"), "", csvCell(report.eligibleStudentsCount() + " Students"),
                csvCell(totalStudentSlots), csvCell(totalStudentAttended),
                csvCell(totalStudentAbsent), csvCell(totalStudentPending),
                csvCell(formatPercentCell(aggregatePct))));
        List<String> totalAbsentRow = new ArrayList<>(List.of(
                csvCell("TOTAL ABSENT"), "", "", "", "", csvCell(totalStudentAbsent), "", ""));
        List<String> totalPctRow = new ArrayList<>(List.of(
                csvCell("SESSION PRESENT %"), "", "", "", "", "", "", csvCell(formatPercentCell(aggregatePct))));

        for (ClassAttendanceReportResponse.SessionColumn col : report.sessions()) {
            totalAttendedRow.add(csvCell(col.attendedCount() + "/" + col.totalStudents()));
            totalAbsentRow.add(csvCell(col.absentCount()));
            totalPctRow.add(csvCell(formatPercentCell(col.presentPercentage())));
        }
        csv.append(String.join(",", totalAttendedRow)).append("\r\n");
        csv.append(String.join(",", totalAbsentRow)).append("\r\n");
        csv.append(String.join(",", totalPctRow)).append("\r\n");
        csv.append("\r\n");

        csv.append(csvCell("EACH DAY ABSENT & PRESENT SUMMARY")).append("\r\n");
        csv.append(String.join(",",
                "Date",
                "Day",
                "Total Classes",
                "Class Sessions",
                "Eligible Students",
                "Total Student Attended",
                "Total Absent",
                "Pending Verification",
                "Total Present %")).append("\r\n");

        long dailySlotsSum = 0;
        long dailyAttendedSum = 0;
        long dailyAbsentSum = 0;
        long dailyPendingSum = 0;
        for (ClassAttendanceReportResponse.DailySummary day : report.dailySummaries()) {
            dailySlotsSum += day.totalRosterSlots();
            dailyAttendedSum += day.totalStudentAttended();
            dailyAbsentSum += day.totalAbsent();
            dailyPendingSum += day.pendingVerificationCount();

            String sessionBriefs = day.sessions().stream()
                    .map(s -> s.scheduledStart().format(timeFmt) + "-" + s.scheduledEnd().format(timeFmt)
                            + " (" + (s.sessionType() == SessionType.REGULAR ? "Regular" : "Extra") + ")")
                    .collect(Collectors.joining("; "));
            String dayOfWeek = day.date().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);

            csv.append(String.join(",",
                    csvCell(day.date()),
                    csvCell(dayOfWeek),
                    csvCell(day.totalClasses()),
                    csvCell(sessionBriefs),
                    csvCell(day.totalRosterSlots()),
                    csvCell(day.totalStudentAttended()),
                    csvCell(day.totalAbsent()),
                    csvCell(day.pendingVerificationCount()),
                    csvCell(formatPercentCell(day.presentPercentage())))).append("\r\n");
        }

        double dailyOverallPct = dailySlotsSum == 0
                ? 0.0
                : roundTwoDecimals((dailyAttendedSum * 100.0) / dailySlotsSum);
        csv.append(String.join(",",
                csvCell("TOTAL"),
                "",
                csvCell(report.totalClasses()),
                "",
                csvCell(dailySlotsSum),
                csvCell(dailyAttendedSum),
                csvCell(dailyAbsentSum),
                csvCell(dailyPendingSum),
                csvCell(formatPercentCell(dailyOverallPct)))).append("\r\n");

        return csv.toString();
    }

    public List<AttendanceRecordResponse> getReportRows(
            Long facultyClassId,
            Long facultyId,
            LocalDate fromDate,
            LocalDate toDate) {
        return getReportRows(facultyClassId, facultyId, fromDate, toDate, null);
    }

    public List<AttendanceRecordResponse> getReportRows(
            Long facultyClassId,
            Long facultyId,
            LocalDate fromDate,
            LocalDate toDate,
            UUID requesterUserId) {
        Long scopedFacultyId = resolveScopedFacultyId(facultyClassId, facultyId, requesterUserId);
        return loadReportRecords(facultyClassId, scopedFacultyId, fromDate, toDate).stream()
                .map(AttendanceRecordResponse::from)
                .toList();
    }

    @Transactional
    public String exportAttendanceCsv(
            Long facultyClassId,
            Long facultyId,
            LocalDate fromDate,
            LocalDate toDate) {
        return exportAttendanceCsv(facultyClassId, facultyId, fromDate, toDate, null);
    }

    @Transactional
    public String exportAttendanceCsv(
            Long facultyClassId,
            Long facultyId,
            LocalDate fromDate,
            LocalDate toDate,
            UUID requesterUserId) {
        Long scopedFacultyId = resolveScopedFacultyId(facultyClassId, facultyId, requesterUserId);
        List<AttendanceRecord> records = loadReportRecords(facultyClassId, scopedFacultyId, fromDate, toDate);
        List<AttendanceSession> distinctSessions = records.stream()
                .map(AttendanceRecord::getSession)
                .distinct()
                .toList();
        expireStaleSessions(distinctSessions, clock.instant());
        StringBuilder csv = new StringBuilder();
        csv.append('\uFEFF');
        csv.append(String.join(",",
                "Session ID",
                "Session Date",
                "Start Time",
                "End Time",
                "Subject Name",
                "Subject Code",
                "Subject Type",
                "Class Mode",
                "Room",
                "Topic Covered",
                "Session Status",
                "Physical Headcount",
                "Roll Number",
                "Registration Number",
                "Student Name",
                "Batch",
                "Department",
                "Student Verification",
                "Attendance Status",
                "GPS Verified",
                "Distance (m)",
                "OTP Verified",
                "Marked At",
                "Override Reason"));
        csv.append("\r\n");

        for (AttendanceRecord r : records) {
            AttendanceSession s = r.getSession();
            FacultyClass fc = s.getFacultyClass();
            Student st = r.getStudent();
            String classMode = s.getSessionType() == SessionType.REGULAR ? "Normal (Regular)" : "Extra";

            csv.append(String.join(",",
                    csvCell(s.getId()),
                    csvCell(s.getSessionDate()),
                    csvCell(s.getScheduledStart()),
                    csvCell(s.getScheduledEnd()),
                    csvCell(fc.getSubjectName()),
                    csvCell(fc.getSubjectCode()),
                    csvCell(fc.getSubjectType()),
                    csvCell(classMode),
                    csvCell(s.getRoomLabel()),
                    csvCell(s.getTopicCovered()),
                    csvCell(s.getStatus()),
                    csvCell(s.getPhysicalHeadcount()),
                    csvCell(st.getRollNumber()),
                    csvCell(st.getRegistrationNumber()),
                    csvCell(st.getUser().getDisplayName()),
                    csvCell(st.getBatchLabel()),
                    csvCell(st.getDepartment().getCode()),
                    csvCell(st.getVerificationStatus()),
                    csvCell(r.getStatus()),
                    csvCell(r.isGpsVerified()),
                    csvCell(r.getDistanceFromCampusMeters()),
                    csvCell(r.isOtpVerified()),
                    csvCell(r.getMarkedAt()),
                    csvCell(r.getOverrideReason())));
            csv.append("\r\n");
        }
        return csv.toString();
    }

    private AttendanceReconciliationResponse buildReconciliation(AttendanceSession session) {
        List<AttendanceRecord> records = recordRepository.findBySessionIdWithDetails(session.getId());
        long present = countStatus(records, AttendanceStatus.PRESENT);
        long pending = countStatus(records, AttendanceStatus.PENDING_VERIFICATION);
        long manual = countStatus(records, AttendanceStatus.MANUAL_OVERRIDE);
        long absent = countStatus(records, AttendanceStatus.ABSENT);
        long total = records.size();

        Integer headcount = session.getPhysicalHeadcount();
        long markedTotal = present + pending + manual;
        Long variance = headcount == null ? null : markedTotal - headcount;

        return new AttendanceReconciliationResponse(
                AttendanceSessionResponse.from(session, maxOpenDuration),
                present,
                pending,
                manual,
                absent,
                total,
                headcount,
                variance);
    }

    private List<AttendanceSession> loadSessionsScoped(Long facultyClassId, Long facultyId) {
        if (facultyClassId != null) {
            if (facultyClassId <= 0) {
                throw new IllegalArgumentException("Faculty class id must be a positive number");
            }
            if (!facultyClassRepository.existsById(facultyClassId)) {
                throw new ResourceNotFoundException("Faculty class not found with id: " + facultyClassId);
            }
            return sessionRepository.findByFacultyClassIdWithDetails(facultyClassId);
        }
        if (facultyId != null) {
            if (facultyId <= 0) {
                throw new IllegalArgumentException("Faculty id must be a positive number");
            }
            if (!facultyRepository.existsById(facultyId)) {
                throw new ResourceNotFoundException("Faculty not found with id: " + facultyId);
            }
            return sessionRepository.findByFacultyIdWithDetails(facultyId);
        }
        return sessionRepository.findAllWithDetails();
    }

    private List<AttendanceRecord> loadReportRecords(
            Long facultyClassId,
            Long facultyId,
            LocalDate fromDate,
            LocalDate toDate) {
        List<AttendanceRecord> records;
        if (facultyClassId != null) {
            if (facultyClassId <= 0) {
                throw new IllegalArgumentException("Faculty class id must be a positive number");
            }
            if (!facultyClassRepository.existsById(facultyClassId)) {
                throw new ResourceNotFoundException("Faculty class not found with id: " + facultyClassId);
            }
            records = recordRepository.findForReportByFacultyClassId(facultyClassId);
        } else if (facultyId != null) {
            if (facultyId <= 0) {
                throw new IllegalArgumentException("Faculty id must be a positive number");
            }
            if (!facultyRepository.existsById(facultyId)) {
                throw new ResourceNotFoundException("Faculty not found with id: " + facultyId);
            }
            records = recordRepository.findForReportByFacultyId(facultyId);
        } else {
            records = recordRepository.findAllForReport();
        }

        return records.stream()
                .filter(r -> fromDate == null || !r.getSession().getSessionDate().isBefore(fromDate))
                .filter(r -> toDate == null || !r.getSession().getSessionDate().isAfter(toDate))
                .toList();
    }

    private void verifyFacultyOrAuthorizedCr(AttendanceSession session, Account actor) {
        FacultyClass fc = session.getFacultyClass();
        if (fc.getFaculty().isActive() && fc.getFaculty().getUser().getId().equals(actor.getId())) {
            return;
        }
        Student student = studentRepository.findByUserIdWithDetails(actor.getId()).orElse(null);
        if (student != null && student.isActive() && student.isCr()) {
            validateStudentClassEligibility(fc, student);
            return;
        }
        throw new AccessDeniedException(
                "Only the class faculty or an authorized CR of this class can record physical headcount");
    }

    private void verifyOverrideAuthority(AttendanceSession session, Account actor) {
        FacultyClass fc = session.getFacultyClass();
        if (fc.getFaculty().isActive() && fc.getFaculty().getUser().getId().equals(actor.getId())) {
            return;
        }
        throw new AccessDeniedException(
                "Only the active class faculty member or an authorized admin can override attendance");
    }

    private static void verifySessionOwnerIfCampus(
            AttendanceSession session,
            UUID requesterUserId,
            String actionDescription) {
        if (requesterUserId != null
                && !session.getFacultyClass().getFaculty().getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only " + actionDescription + " for your own classes");
        }
    }

    private Long resolveScopedFacultyId(
            Long requestedFacultyClassId,
            Long requestedFacultyId,
            UUID requesterUserId) {
        if (requesterUserId == null) {
            return requestedFacultyId;
        }
        Faculty callerFaculty = facultyRepository.findByUserIdWithDetails(requesterUserId)
                .filter(Faculty::isVerifiedActive)
                .orElseThrow(() -> new AccessDeniedException("Verified faculty access is required"));

        if (requestedFacultyClassId != null) {
            if (requestedFacultyClassId <= 0) {
                throw new IllegalArgumentException("Faculty class id must be a positive number");
            }
            FacultyClass fc = facultyClassRepository.findByIdWithDetails(requestedFacultyClassId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Faculty class not found with id: " + requestedFacultyClassId));
            if (!fc.getFaculty().getId().equals(callerFaculty.getId())) {
                throw new AccessDeniedException("You can only access sessions and reports for your own classes");
            }
        }
        if (requestedFacultyId != null) {
            if (requestedFacultyId <= 0) {
                throw new IllegalArgumentException("Faculty id must be a positive number");
            }
            if (!requestedFacultyId.equals(callerFaculty.getId())) {
                throw new AccessDeniedException("You can only access sessions and reports for your own faculty profile");
            }
        }
        return (requestedFacultyClassId == null && requestedFacultyId == null)
                ? callerFaculty.getId()
                : requestedFacultyId;
    }

    private Account resolveClosingActor(AttendanceSession session, UUID closedByUserId) {
        if (closedByUserId != null) {
            return findActiveAccount(closedByUserId, "Closing actor");
        }
        return session.getFacultyClass().getFaculty().getUser();
    }

    private void validateStudentClassEligibility(FacultyClass facultyClass, Student student) {
        Long studentDeptId = student.getDepartment().getId();
        boolean deptAllowed = facultyClass.getAllowedDepartments().stream()
                .anyMatch(dept -> dept.getId().equals(studentDeptId));
        if (!deptAllowed) {
            throw new IllegalArgumentException(
                    "Your department (" + student.getDepartment().getCode() + ") is not part of this class");
        }
        if (!facultyClass.getSemester().getId().equals(student.getSemester().getId())) {
            throw new IllegalArgumentException("Your semester does not match this class semester");
        }
        String classBatch = facultyClass.getBatchLabel();
        if (classBatch != null && !classBatch.equals(student.getBatchLabel())) {
            throw new IllegalArgumentException("Your batch (" + student.getBatchLabel() + ") does not match");
        }
        if (!facultyClass.isOpenToDepartments()
                && !enrollmentRepository.existsByFacultyClassIdAndStudentIdAndActiveTrue(
                        facultyClass.getId(), student.getId())) {
            throw new IllegalArgumentException("You must join this class before marking attendance");
        }
    }

    private void validateGpsSignal(
            Double lat,
            Double lng,
            Double accuracyMeters,
            Instant capturedAt,
            Instant now) {
        if (lat == null || !Double.isFinite(lat) || lat < -90.0 || lat > 90.0) {
            throw new IllegalArgumentException("Invalid latitude coordinate");
        }
        if (lng == null || !Double.isFinite(lng) || lng < -180.0 || lng > 180.0) {
            throw new IllegalArgumentException("Invalid longitude coordinate");
        }
        if (accuracyMeters == null || !Double.isFinite(accuracyMeters) || accuracyMeters <= 0.0) {
            throw new IllegalArgumentException("GPS accuracy must be positive");
        }
        if (accuracyMeters > maxGpsAccuracyMeters) {
            throw new IllegalArgumentException(
                    "GPS accuracy is too coarse (" + Math.round(accuracyMeters)
                            + "m; maximum allowed " + Math.round(maxGpsAccuracyMeters) + "m)");
        }
        if (capturedAt == null) {
            throw new IllegalArgumentException("GPS timestamp is required");
        }
        if (capturedAt.isAfter(now.plusSeconds(MAX_FUTURE_CLOCK_SKEW_SECONDS))) {
            throw new IllegalArgumentException("GPS timestamp cannot be in the future");
        }
        if (capturedAt.isBefore(now.minusSeconds(maxGpsFixAgeSeconds))) {
            throw new IllegalArgumentException(
                    "GPS reading is stale (older than " + maxGpsFixAgeSeconds + " seconds); refresh location");
        }
    }

    private static boolean isValidCoordinatePair(Double lat, Double lng) {
        return lat != null && lng != null
                && Double.isFinite(lat) && lat >= -90.0 && lat <= 90.0
                && Double.isFinite(lng) && lng >= -180.0 && lng <= 180.0;
    }

    private static String buildUnverifiedLocationNote(String rawFailureReason) {
        String base = "Location not verified - pending manual review";
        if (rawFailureReason == null) {
            return base;
        }
        String cleaned = rawFailureReason.trim().replaceAll("\\s+", " ");
        if (cleaned.isEmpty()) {
            return base;
        }
        String combined = "Location not verified (" + cleaned + ")";
        return combined.length() <= 250 ? combined : combined.substring(0, 247) + "...";
    }

    private int resolveOtpValidityMinutes(Integer requestedMinutes) {
        int value = requestedMinutes != null ? requestedMinutes : defaultOtpValidityMinutes;
        if (value < MIN_OTP_VALIDITY_MINUTES || value > MAX_OTP_VALIDITY_MINUTES) {
            throw new IllegalArgumentException(
                    "OTP validity must be between " + MIN_OTP_VALIDITY_MINUTES
                            + " and " + MAX_OTP_VALIDITY_MINUTES + " minutes");
        }
        return value;
    }

    private String generateSixDigitOtp() {
        return String.format("%06d", SECURE_RANDOM.nextInt(OTP_BOUND));
    }

    private String hashOtp(String rawOtp) {
        byte[] saltBytes = new byte[OTP_SALT_BYTES];
        SECURE_RANDOM.nextBytes(saltBytes);
        String saltHex = HEX.formatHex(saltBytes);
        String digestHex = computeHmacSha256Hex(saltHex + ":" + rawOtp);
        return saltHex + ":" + digestHex;
    }

    private boolean verifyOtp(String candidateOtp, String storedHash) {
        if (candidateOtp == null || storedHash == null) {
            return false;
        }
        int sepIndex = storedHash.indexOf(':');
        if (sepIndex <= 0 || sepIndex == storedHash.length() - 1) {
            return false;
        }
        String saltHex = storedHash.substring(0, sepIndex);
        String expectedDigestHex = storedHash.substring(sepIndex + 1);
        String actualDigestHex = computeHmacSha256Hex(saltHex + ":" + candidateOtp);
        return MessageDigest.isEqual(
                expectedDigestHex.getBytes(StandardCharsets.UTF_8),
                actualDigestHex.getBytes(StandardCharsets.UTF_8));
    }

    private String computeHmacSha256Hex(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(otpHmacKeyBytes, "HmacSHA256"));
            byte[] rawDigest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(rawDigest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute attendance OTP HMAC", ex);
        }
    }

    public static double calculateDistanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double deltaPhi = Math.toRadians(lat2 - lat1);
        double deltaLambda = Math.toRadians(lng2 - lng1);

        double a = Math.sin(deltaPhi / 2.0) * Math.sin(deltaPhi / 2.0)
                + Math.cos(phi1) * Math.cos(phi2) * Math.sin(deltaLambda / 2.0) * Math.sin(deltaLambda / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return EARTH_RADIUS_METERS * c;
    }

    private List<StudentTimelineEntry> loadMergedStudentTimeline(Student student) {
        List<AttendanceRecord> existingRecords = recordRepository.findByStudentIdWithDetails(student.getId());
        Map<Long, AttendanceRecord> recordBySessionId = new LinkedHashMap<>();
        Map<Long, AttendanceSession> sessionsById = new LinkedHashMap<>();

        for (AttendanceRecord r : existingRecords) {
            AttendanceSession s = r.getSession();
            if (s.getStatus() == AttendanceSessionStatus.CANCELLED) {
                continue;
            }
            recordBySessionId.put(s.getId(), r);
            sessionsById.putIfAbsent(s.getId(), s);
        }

        if (student.getVerificationStatus() != StudentVerificationStatus.REJECTED) {
            List<AttendanceSession> eligibleSessions = sessionRepository.findEligibleSessionsForStudent(
                    student.getId(),
                    student.getDepartment().getId(),
                    student.getSemester().getId(),
                    student.getBatchLabel());
            for (AttendanceSession s : eligibleSessions) {
                if (s.getStatus() != AttendanceSessionStatus.CANCELLED) {
                    sessionsById.putIfAbsent(s.getId(), s);
                }
            }
        }

        List<AttendanceSession> allSessions = new ArrayList<>(sessionsById.values());
        expireStaleSessions(allSessions, clock.instant());

        return allSessions.stream()
                .filter(s -> s.getStatus() != AttendanceSessionStatus.CANCELLED)
                .sorted(Comparator
                        .comparing(AttendanceSession::getSessionDate).reversed()
                        .thenComparing(AttendanceSession::getScheduledStart, Comparator.reverseOrder())
                        .thenComparing(AttendanceSession::getId, Comparator.reverseOrder()))
                .map(s -> {
                    AttendanceRecord rec = recordBySessionId.get(s.getId());
                    String state = resolveSessionStudentState(s, rec);
                    return new StudentTimelineEntry(s, rec, state);
                })
                .toList();
    }

    private static StudentAttendanceCalendarResponse.DayEntry toStudentDayEntry(
            LocalDate date,
            List<StudentTimelineEntry> entries) {
        int presentCount = 0;
        int pendingCount = 0;
        int absentCount = 0;
        int liveCount = 0;
        List<StudentAttendanceCalendarResponse.SessionItem> items = new ArrayList<>();

        List<StudentTimelineEntry> ordered = entries.stream()
                .sorted(Comparator
                        .comparing((StudentTimelineEntry e) -> e.session().getScheduledStart())
                        .thenComparing(e -> e.session().getId()))
                .toList();

        for (StudentTimelineEntry entry : ordered) {
            String state = entry.state();
            if ("PRESENT".equals(state) || "MANUAL_OVERRIDE".equals(state)) {
                presentCount++;
            } else if ("PENDING_VERIFICATION".equals(state)) {
                pendingCount++;
            } else if ("ABSENT".equals(state)) {
                absentCount++;
            } else if ("LIVE".equals(state)) {
                liveCount++;
            }

            AttendanceSession s = entry.session();
            FacultyClass fc = s.getFacultyClass();
            AttendanceRecord rec = entry.record();
            items.add(new StudentAttendanceCalendarResponse.SessionItem(
                    s.getId(),
                    fc.getId(),
                    fc.getSubjectName(),
                    fc.getSubjectCode(),
                    fc.getSubjectType(),
                    s.getSessionDate(),
                    s.getScheduledStart(),
                    s.getScheduledEnd(),
                    s.getSessionType(),
                    s.getRoomLabel(),
                    s.getTopicCovered(),
                    s.getStatus(),
                    state,
                    rec != null,
                    rec != null ? rec.getMarkedAt() : null));
        }

        int finalized = presentCount + pendingCount + absentCount;
        String dayState;
        if (finalized == 0) {
            dayState = liveCount > 0 ? "LIVE" : "NONE";
        } else if (presentCount == finalized) {
            dayState = "PRESENT";
        } else if (absentCount == finalized) {
            dayState = "ABSENT";
        } else {
            dayState = "PARTIAL";
        }

        return new StudentAttendanceCalendarResponse.DayEntry(
                date,
                dayState,
                finalized,
                presentCount,
                pendingCount,
                absentCount,
                liveCount,
                items);
    }

    private List<Student> resolveClassRoster(FacultyClass fc, List<AttendanceRecord> records) {
        Map<Long, Student> rosterByStudentId = new LinkedHashMap<>();
        for (AttendanceRecord record : records) {
            Student student = record.getStudent();
            rosterByStudentId.putIfAbsent(student.getId(), student);
        }
        for (ClassEnrollment enrollment : enrollmentRepository.findByFacultyClassIdWithDetails(fc.getId())) {
            Student student = enrollment.getStudent();
            if (student.isActive()) {
                rosterByStudentId.putIfAbsent(student.getId(), student);
            }
        }
        if (fc.isOpenToDepartments()) {
            Set<Long> allowedDeptIds = fc.getAllowedDepartments().stream()
                    .map(Department::getId)
                    .collect(Collectors.toSet());
            if (!allowedDeptIds.isEmpty()) {
                String classBatch = fc.getBatchLabel();
                for (Student student : studentRepository.findEligibleRosterForClass(
                        fc.getSemester().getId(), allowedDeptIds)) {
                    if (classBatch == null || classBatch.equals(student.getBatchLabel())) {
                        rosterByStudentId.putIfAbsent(student.getId(), student);
                    }
                }
            }
        }
        return rosterByStudentId.values().stream()
                .sorted(Comparator.comparing(Student::getRollNumber, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private FacultyClass loadClassWithOwnerCheck(Long facultyClassId, UUID requesterUserId) {
        if (facultyClassId == null || facultyClassId <= 0) {
            throw new IllegalArgumentException("Faculty class id must be a positive number");
        }
        FacultyClass fc = facultyClassRepository.findByIdWithDetails(facultyClassId)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty class not found with id: " + facultyClassId));
        if (requesterUserId != null && !fc.getFaculty().getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only view attendance reports for your own classes");
        }
        return fc;
    }

    private static String resolveSessionStudentState(AttendanceSession session, AttendanceRecord record) {
        if (record != null) {
            return record.getStatus().name();
        }
        return session.getStatus() == AttendanceSessionStatus.OPEN ? "LIVE" : AttendanceStatus.ABSENT.name();
    }

    private static int compareStudentsByRegistration(Student a, Student b) {
        String regA = normalizeRegistrationForSort(a.getRegistrationNumber());
        String regB = normalizeRegistrationForSort(b.getRegistrationNumber());
        if (regA == null && regB != null) {
            return 1;
        }
        if (regA != null && regB == null) {
            return -1;
        }
        if (regA != null) {
            int regCmp = compareNaturalIgnoreCase(regA, regB);
            if (regCmp != 0) {
                return regCmp;
            }
        }
        String nameA = a.getUser().getDisplayName() != null ? a.getUser().getDisplayName() : "";
        String nameB = b.getUser().getDisplayName() != null ? b.getUser().getDisplayName() : "";
        int nameCmp = String.CASE_INSENSITIVE_ORDER.compare(nameA, nameB);
        if (nameCmp != 0) {
            return nameCmp;
        }
        return Comparator.<Long>nullsLast(Comparator.naturalOrder()).compare(a.getId(), b.getId());
    }

    private static String normalizeRegistrationForSort(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static int compareNaturalIgnoreCase(String left, String right) {
        int i = 0;
        int j = 0;
        while (i < left.length() && j < right.length()) {
            char c1 = left.charAt(i);
            char c2 = right.charAt(j);
            if (Character.isDigit(c1) && Character.isDigit(c2)) {
                int iEnd = i;
                while (iEnd < left.length() && Character.isDigit(left.charAt(iEnd))) {
                    iEnd++;
                }
                int jEnd = j;
                while (jEnd < right.length() && Character.isDigit(right.charAt(jEnd))) {
                    jEnd++;
                }
                String numA = stripLeadingZeros(left.substring(i, iEnd));
                String numB = stripLeadingZeros(right.substring(j, jEnd));
                if (numA.length() != numB.length()) {
                    return Integer.compare(numA.length(), numB.length());
                }
                int digitCmp = numA.compareTo(numB);
                if (digitCmp != 0) {
                    return digitCmp;
                }
                int lenCmp = Integer.compare(iEnd - i, jEnd - j);
                if (lenCmp != 0) {
                    return lenCmp;
                }
                i = iEnd;
                j = jEnd;
            } else {
                int charCmp = Character.compare(Character.toLowerCase(c1), Character.toLowerCase(c2));
                if (charCmp != 0) {
                    return charCmp;
                }
                i++;
                j++;
            }
        }
        return Integer.compare(left.length() - i, right.length() - j);
    }

    private static String stripLeadingZeros(String digits) {
        int idx = 0;
        while (idx < digits.length() && digits.charAt(idx) == '0') {
            idx++;
        }
        return digits.substring(idx);
    }

    private static void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("From date cannot be after To date");
        }
    }

    private static String formatPercentCell(double value) {
        return String.format(Locale.US, "%.2f%%", value);
    }

    private static String formatCsvMarkState(String state) {
        return switch (state) {
            case "PRESENT", "MANUAL_OVERRIDE" -> "P";
            case "PENDING_VERIFICATION" -> "Pending";
            case "ABSENT" -> "A";
            case "LIVE" -> "Live";
            default -> state;
        };
    }

    private record StudentTimelineEntry(AttendanceSession session, AttendanceRecord record, String state) {
    }

    private static long countStatus(List<AttendanceRecord> records, AttendanceStatus target) {
        return records.stream().filter(r -> r.getStatus() == target).count();
    }

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static String csvCell(Object value) {
        if (value == null) {
            return "";
        }
        String str = String.valueOf(value);
        if (!str.isEmpty()) {
            char first = str.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                str = "'" + str;
            }
        }
        boolean needsQuotes = str.indexOf(',') >= 0
                || str.indexOf('"') >= 0
                || str.indexOf('\n') >= 0
                || str.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return str;
        }
        return '"' + str.replace("\"", "\"\"") + '"';
    }

    private FacultyClass findActiveFacultyClass(Long facultyClassId) {
        if (facultyClassId == null || facultyClassId <= 0) {
            throw new IllegalArgumentException("Faculty class id must be a positive number");
        }
        FacultyClass facultyClass = facultyClassRepository.findByIdWithDetails(facultyClassId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Faculty class not found with id: " + facultyClassId));
        if (!facultyClass.isActive()) {
            throw new IllegalArgumentException("Cannot start attendance session for an inactive class");
        }
        if (!facultyClass.getFaculty().isVerifiedActive()) {
            throw new IllegalArgumentException(
                    "Cannot start attendance session for an unverified or inactive faculty member");
        }
        return facultyClass;
    }

    private AttendanceSession findSessionOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Attendance session id must be a positive number");
        }
        return sessionRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance session not found with id: " + id));
    }

    private Student findActiveStudentByUserId(UUID userId) {
        Objects.requireNonNull(userId, "Student user id is required");
        Student student = studentRepository.findByUserIdWithDetails(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
        if (!student.isActive()) {
            throw new IllegalArgumentException("Student profile is not active");
        }
        return student;
    }

    private Account findActiveAccount(UUID userId, String label) {
        if (userId == null) {
            throw new IllegalArgumentException(label + " user id is required");
        }
        Account account = accountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(label + " account not found with id: " + userId));
        if (account.getAccountStatus() != Account.Status.ACTIVE) {
            throw new IllegalArgumentException(label + " account is not active");
        }
        return account;
    }

    private Admin findActiveAdmin(UUID adminId) {
        if (adminId == null) {
            throw new IllegalArgumentException("Admin id is required");
        }
        if (adminRepository == null) {
            throw new IllegalStateException("Admin repository is not configured");
        }
        Admin admin = adminRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin account not found with id: " + adminId));
        if (!admin.isActive()) {
            throw new IllegalArgumentException("Admin account is not active");
        }
        return admin;
    }
}
