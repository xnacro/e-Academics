package com.eacademics.server;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.eacademics.server.dto.AttendanceRecordResponse;
import com.eacademics.server.dto.AttendanceSessionResponse;
import com.eacademics.server.dto.ClassAttendanceReportResponse;
import com.eacademics.server.dto.MarkAttendanceRequest;
import com.eacademics.server.dto.OverrideAttendanceRequest;
import com.eacademics.server.dto.RecordHeadcountRequest;
import com.eacademics.server.dto.RegenerateOtpRequest;
import com.eacademics.server.dto.SessionAttendanceSheetResponse;
import com.eacademics.server.dto.StartAttendanceSessionRequest;
import com.eacademics.server.dto.StudentAttendanceCalendarResponse;
import com.eacademics.server.dto.StudentSubjectAttendanceSummaryResponse;
import com.eacademics.server.dto.VerifyStudentRequest;
import com.eacademics.server.entity.AcademicYear;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.AttendanceRecord;
import com.eacademics.server.entity.AttendanceSession;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.Student;
import com.eacademics.server.entity.TimetableSlot;
import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.enums.AttendanceStatus;
import com.eacademics.server.enums.FacultyVerificationStatus;
import com.eacademics.server.enums.SessionType;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.enums.SubjectType;
import com.eacademics.server.exception.AttendanceSessionExpiredException;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.AttendanceRecordRepository;
import com.eacademics.server.repository.AttendanceSessionRepository;
import com.eacademics.server.repository.ClassEnrollmentRepository;
import com.eacademics.server.repository.DepartmentRepository;
import com.eacademics.server.repository.FacultyClassRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.SemesterRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.repository.StudentVerificationLogRepository;
import com.eacademics.server.services.AttendanceOtpAttemptService;
import com.eacademics.server.services.AttendanceSessionService;
import com.eacademics.server.services.StudentService;
import com.eacademics.server.services.TimetableSlotService;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AttendanceWorkflowTests {

    @Mock
    private AttendanceSessionRepository sessionRepository;

    @Mock
    private AttendanceRecordRepository recordRepository;

    @Mock
    private AttendanceOtpAttemptService otpAttemptService;

    @Mock
    private FacultyClassRepository facultyClassRepository;

    @Mock
    private ClassEnrollmentRepository enrollmentRepository;

    @Mock
    private TimetableSlotService timetableSlotService;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private FacultyRepository facultyRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private StudentVerificationLogRepository verificationLogRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private SemesterRepository semesterRepository;

    private AttendanceSessionService attendanceSessionService;

    @BeforeEach
    void setUp() {
        attendanceSessionService = new AttendanceSessionService(
                sessionRepository,
                recordRepository,
                otpAttemptService,
                facultyClassRepository,
                enrollmentRepository,
                timetableSlotService,
                studentRepository,
                facultyRepository,
                accountRepository,
                "unit-test-attendance-hmac-secret-key-2026",
                5,
                24.9225,
                86.2225,
                250,
                150.0,
                120L);
    }

    @Test
    void formatSubjectNamePreservesAcronymsAndConnectors() {
        assertEquals(
                "Data Structures and Algorithms & DBMS",
                FacultyClass.formatSubjectName("  data   structures and algorithms & dbms  "));
        assertEquals(
                "Machine Learning with IoT & AI",
                FacultyClass.formatSubjectName("MACHINE LEARNING WITH IOT & AI"));
    }

    @Test
    void startRegularSessionWithAddToRoutineLinksTimetableSlotAndHashesOtp() {
        FacultyClass facultyClass = buildSampleFacultyClass(10L, 1L, true);
        LocalDate date = LocalDate.of(2026, 12, 9);
        LocalTime start = LocalTime.of(10, 0);
        LocalTime end = LocalTime.of(11, 0);

        TimetableSlot createdSlot = new TimetableSlot(facultyClass, DayOfWeek.WEDNESDAY, start, end, "B-204");
        ReflectionTestUtils.setField(createdSlot, "id", 55L);

        when(facultyClassRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(facultyClass));
        when(sessionRepository.existsByFacultyClassIdAndStatus(eq(10L), any())).thenReturn(false);
        when(timetableSlotService.ensureSlotForSession(facultyClass, DayOfWeek.WEDNESDAY, start, end, "B-204"))
                .thenReturn(createdSlot);

        AtomicReference<AttendanceSession> persistedSession = new AtomicReference<>();
        when(sessionRepository.saveAndFlush(any(AttendanceSession.class))).thenAnswer(inv -> {
            AttendanceSession s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 99L);
            persistedSession.set(s);
            return s;
        });

        StartAttendanceSessionRequest req = new StartAttendanceSessionRequest(
                10L, date, start, end, SessionType.REGULAR, true, "B-204", "Graphs BFS", 42, 6,
                null, null, null);

        AttendanceSessionResponse resp = attendanceSessionService.startSession(req);

        assertEquals(99L, resp.id());
        assertEquals(55L, resp.timetableSlotId());
        assertEquals("Normal (Regular)", resp.classModeLabel());
        assertNotNull(resp.generatedOtp());
        assertTrue(resp.generatedOtp().matches("^[0-9]{6}$"));
        assertNotNull(persistedSession.get());
        assertTrue(persistedSession.get().getOtpHash().contains(":"));
        assertNotEquals(resp.generatedOtp(), persistedSession.get().getOtpHash());
    }

    @Test
    void startExtraSessionRejectsAddToRoutine() {
        FacultyClass facultyClass = buildSampleFacultyClass(10L, 1L, true);
        when(facultyClassRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(facultyClass));
        when(sessionRepository.existsByFacultyClassIdAndStatus(eq(10L), any())).thenReturn(false);

        StartAttendanceSessionRequest req = new StartAttendanceSessionRequest(
                10L,
                LocalDate.of(2026, 12, 9),
                LocalTime.of(14, 0),
                LocalTime.of(15, 0),
                SessionType.EXTRA,
                true,
                "Lab 1",
                null,
                null,
                5,
                null,
                null,
                null);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> attendanceSessionService.startSession(req));
        assertTrue(ex.getMessage().contains("REGULAR"));
    }

    @Test
    void pendingStudentMarksPendingVerificationAndGeofenceBlocksOutsiders() {
        FacultyClass facultyClass = buildSampleFacultyClass(10L, 1L, true);
        LocalDate date = LocalDate.of(2026, 12, 9);
        LocalTime start = LocalTime.of(10, 0);
        LocalTime end = LocalTime.of(11, 0);

        when(facultyClassRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(facultyClass));
        when(sessionRepository.existsByFacultyClassIdAndStatus(eq(10L), any())).thenReturn(false);

        AtomicReference<AttendanceSession> savedSessionRef = new AtomicReference<>();
        when(sessionRepository.saveAndFlush(any(AttendanceSession.class))).thenAnswer(inv -> {
            AttendanceSession s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 101L);
            savedSessionRef.set(s);
            return s;
        });

        AttendanceSessionResponse started = attendanceSessionService.startSession(
                new StartAttendanceSessionRequest(
                        10L, date, start, end, SessionType.REGULAR, false, "B-204", "Intro", null, 5,
                        24.9225, 86.2225, 250));

        UUID studentUserId = UUID.randomUUID();
        Student pendingStudent = buildSampleStudent(20L, studentUserId, 1L, 1L, "2025-2029",
                StudentVerificationStatus.PENDING);

        when(sessionRepository.findByIdWithDetails(101L)).thenAnswer(inv -> Optional.of(savedSessionRef.get()));
        when(studentRepository.findByUserIdWithDetails(studentUserId)).thenReturn(Optional.of(pendingStudent));
        when(recordRepository.existsBySessionIdAndStudentId(101L, 20L)).thenReturn(false);
        when(otpAttemptService.getFailedAttemptCount(101L, 20L)).thenReturn((short) 0);
        when(otpAttemptService.getMaxAttempts()).thenReturn(5);
        when(recordRepository.saveAndFlush(any(AttendanceRecord.class))).thenAnswer(inv -> {
            AttendanceRecord r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", 301L);
            return r;
        });

        // Wrong OTP records failed attempt cleanly
        when(otpAttemptService.recordFailedAttempt(eq(101L), eq(20L), any(Instant.class))).thenReturn((short) 1);
        assertThrows(IllegalArgumentException.class, () -> attendanceSessionService.markAttendance(
                101L,
                new MarkAttendanceRequest(studentUserId, "999999", 24.9225, 86.2225, 18.0, Instant.now())));
        verify(otpAttemptService).recordFailedAttempt(eq(101L), eq(20L), any(Instant.class));

        // Outside campus geofence is blocked even with valid OTP
        assertThrows(IllegalArgumentException.class, () -> attendanceSessionService.markAttendance(
                101L,
                new MarkAttendanceRequest(studentUserId, started.generatedOtp(), 25.0000, 86.3000, 15.0,
                        Instant.now())));

        // Valid OTP inside campus radius records PENDING_VERIFICATION for pending student
        AttendanceRecordResponse marked = attendanceSessionService.markAttendance(
                101L,
                new MarkAttendanceRequest(studentUserId, started.generatedOtp(), 24.9228, 86.2227, 20.0,
                        Instant.now()));

        assertEquals(AttendanceStatus.PENDING_VERIFICATION, marked.status());
        assertTrue(marked.otpVerified());
        assertTrue(marked.gpsVerified());
    }

    @Test
    void verifyStudentPromotesPendingAttendanceRecordsToPresent() {
        StudentService studentService = new StudentService(
                studentRepository,
                verificationLogRepository,
                recordRepository,
                accountRepository,
                departmentRepository,
                semesterRepository,
                facultyRepository);

        UUID studentUserId = UUID.randomUUID();
        UUID verifierUserId = UUID.randomUUID();

        Account studentUser = mock(Account.class);
        lenient().when(studentUser.getId()).thenReturn(studentUserId);
        lenient().when(studentUser.getDisplayName()).thenReturn("Rahul Kumar");

        Account verifier = mock(Account.class);
        when(verifier.getId()).thenReturn(verifierUserId);
        when(verifier.getDisplayName()).thenReturn("Prof. Manish Kumar");
        when(verifier.getAccountStatus()).thenReturn(Account.Status.ACTIVE);

        Department dept = mock(Department.class);
        when(dept.getId()).thenReturn(1L);
        when(dept.getCode()).thenReturn("CSE_AI_ML");
        when(dept.getName()).thenReturn("CSE (AI & ML)");

        AcademicYear ay = mock(AcademicYear.class);
        when(ay.getLabel()).thenReturn("2025-2026");

        Semester sem = mock(Semester.class);
        when(sem.getId()).thenReturn(1L);
        when(sem.getSemesterNumber()).thenReturn((short) 1);
        when(sem.getName()).thenReturn("Semester 1");
        when(sem.getAcademicYear()).thenReturn(ay);

        Student student = mock(Student.class);
        when(student.getId()).thenReturn(42L);
        when(student.getUser()).thenReturn(studentUser);
        when(student.getDepartment()).thenReturn(dept);
        when(student.getSemester()).thenReturn(sem);
        when(student.getRollNumber()).thenReturn("25CS01");
        when(student.getBatchLabel()).thenReturn("2025-2029");
        when(student.getVerificationStatus()).thenReturn(StudentVerificationStatus.PENDING,
                StudentVerificationStatus.VERIFIED);

        when(studentRepository.findByIdWithDetails(42L)).thenReturn(Optional.of(student));
        when(accountRepository.findById(verifierUserId)).thenReturn(Optional.of(verifier));
        when(facultyRepository.existsByUserIdAndActiveTrueAndVerificationStatus(
                verifierUserId, FacultyVerificationStatus.VERIFIED)).thenReturn(true);
        when(studentRepository.saveAndFlush(student)).thenReturn(student);

        studentService.verifyOrReject(42L, new VerifyStudentRequest(verifierUserId, true, "Verified ID card", false));

        verify(student).verify(eq(verifier), any(Instant.class));
        verify(recordRepository).promotePendingRecordsToPresent(42L);
        verify(verificationLogRepository).flush();
    }

    @Test
    void exportAttendanceCsvIncludesClassModeAndEscapesFormulaCells() {
        FacultyClass facultyClass = buildSampleFacultyClass(10L, 1L, true);
        AttendanceSession extraSession = new AttendanceSession(
                facultyClass,
                null,
                LocalDate.of(2026, 12, 9),
                LocalTime.of(15, 0),
                LocalTime.of(16, 0),
                SessionType.EXTRA,
                "Lab 2",
                "=1+1",
                null,
                "salt:hash",
                Instant.now().plusSeconds(300),
                24.9225,
                86.2225,
                250);
        ReflectionTestUtils.setField(extraSession, "id", 77L);

        Student student = buildSampleStudent(20L, UUID.randomUUID(), 1L, 1L, "2025-2029",
                StudentVerificationStatus.VERIFIED);
        AttendanceRecord rec = AttendanceRecord.createVerifiedSubmission(
                extraSession, student, AttendanceStatus.PRESENT,
                24.9225, 86.2225, 10.0, 12.5, true, true, (short) 1, Instant.now());

        when(facultyClassRepository.existsById(10L)).thenReturn(true);
        when(recordRepository.findForReportByFacultyClassId(10L)).thenReturn(List.of(rec));

        String csv = attendanceSessionService.exportAttendanceCsv(10L, null, null, null);

        assertTrue(csv.startsWith("\uFEFFSession ID,"));
        assertTrue(csv.contains(",Roll Number,Registration Number,"));
        assertTrue(csv.contains(",25CS01,25151109001,"));
        assertTrue(csv.contains(",Extra,"));
        assertTrue(csv.contains(",'=1+1,"));
        assertTrue(csv.contains(",PRESENT,"));
    }

    @Test
    void studentNormalizesAndLocksRegistrationNumberWhenVerified() {
        Account user = mock(Account.class);
        Department dept = mock(Department.class);
        Semester sem = mock(Semester.class);

        Student student = new Student(user, dept, sem, " 25cs01 ", " 25151109001 ", "2025-2029");
        assertEquals("25CS01", student.getRollNumber());
        assertEquals("25151109001", student.getRegistrationNumber());

        student.updatePendingDetails(dept, sem, "25CS02", "   ", "2025-2029");
        assertEquals("25CS02", student.getRollNumber());
        assertNull(student.getRegistrationNumber());

        student.updatePendingDetails(dept, sem, "25CS02", "reg-2025-02", "2025-2029");
        assertEquals("REG-2025-02", student.getRegistrationNumber());

        student.verify(mock(Account.class), Instant.now());
        assertThrows(IllegalArgumentException.class,
                () -> student.updatePendingDetails(dept, sem, "25CS03", "REG-999", "2025-2029"));
    }

    @Test
    void sessionSheetSplitsPresentAndNotPresentStudentsAndRejectsOtherFaculty() {
        FacultyClass fc = buildSampleFacultyClass(12L, 3L, true);
        UUID ownerUserId = fc.getFaculty().getUser().getId();
        AttendanceSession session = new AttendanceSession(
                fc,
                null,
                LocalDate.of(2026, 12, 10),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                SessionType.REGULAR,
                "Room 129",
                null,
                null,
                "salt:hash",
                Instant.now().plusSeconds(300),
                24.9225,
                86.2225,
                250);
        ReflectionTestUtils.setField(session, "id", 88L);

        Student presentStudent = buildSampleStudent(101L, UUID.randomUUID(), 3L, 1L, "2025-2029",
                StudentVerificationStatus.VERIFIED);
        when(presentStudent.getRollNumber()).thenReturn("25CS01");

        Student explicitAbsentStudent = buildSampleStudent(102L, UUID.randomUUID(), 3L, 1L, "2025-2029",
                StudentVerificationStatus.VERIFIED);
        when(explicitAbsentStudent.getRollNumber()).thenReturn("25CS02");

        Student notMarkedStudent = buildSampleStudent(103L, UUID.randomUUID(), 3L, 1L, "2025-2029",
                StudentVerificationStatus.PENDING);
        when(notMarkedStudent.getRollNumber()).thenReturn("25CS03");

        Student otherBatchStudent = buildSampleStudent(104L, UUID.randomUUID(), 3L, 1L, "2024-2028",
                StudentVerificationStatus.VERIFIED);

        AttendanceRecord presentRecord = mock(AttendanceRecord.class);
        when(presentRecord.getStudent()).thenReturn(presentStudent);
        when(presentRecord.getStatus()).thenReturn(AttendanceStatus.PRESENT);
        when(presentRecord.getDistanceFromCampusMeters()).thenReturn(15.0);
        when(presentRecord.isGpsVerified()).thenReturn(true);
        when(presentRecord.isOtpVerified()).thenReturn(true);

        AttendanceRecord absentRecord = mock(AttendanceRecord.class);
        when(absentRecord.getStudent()).thenReturn(explicitAbsentStudent);
        when(absentRecord.getStatus()).thenReturn(AttendanceStatus.ABSENT);

        when(sessionRepository.findByIdWithDetails(88L)).thenReturn(Optional.of(session));
        when(recordRepository.findBySessionIdWithDetails(88L))
                .thenReturn(List.of(presentRecord, absentRecord));
        when(enrollmentRepository.findByFacultyClassIdWithDetails(12L)).thenReturn(List.of());
        when(studentRepository.findEligibleRosterForClass(eq(1L), anySet()))
                .thenReturn(List.of(presentStudent, explicitAbsentStudent, notMarkedStudent, otherBatchStudent));

        SessionAttendanceSheetResponse sheet = attendanceSessionService.getSessionSheet(88L, ownerUserId);
        assertEquals(1, sheet.presentCount());
        assertEquals(0, sheet.pendingVerificationCount());
        assertEquals(1, sheet.absentCount());
        assertEquals(1, sheet.notMarkedCount());
        assertEquals(3, sheet.totalRosterCount());
        assertEquals(1, sheet.presentStudents().size());
        assertEquals("25CS01", sheet.presentStudents().getFirst().rollNumber());
        assertEquals(2, sheet.absentStudents().size());
        assertEquals("25CS02", sheet.absentStudents().get(0).rollNumber());
        assertEquals("25CS03", sheet.absentStudents().get(1).rollNumber());

        assertThrows(AccessDeniedException.class,
                () -> attendanceSessionService.getSessionSheet(88L, UUID.randomUUID()));
    }

    private AttendanceSessionService createCappedService(Instant fixedNow, Duration cap) {
        return new AttendanceSessionService(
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
                "unit-test-attendance-hmac-secret-key-2026",
                5,
                24.9225,
                86.2225,
                250,
                150.0,
                120L,
                cap,
                Clock.fixed(fixedNow, ZoneOffset.UTC));
    }

    private AttendanceSession buildOpenSession(Long id, FacultyClass fc, Instant createdAt) {
        AttendanceSession session = new AttendanceSession(
                fc, null, LocalDate.of(2026, 12, 12), LocalTime.of(1, 0), LocalTime.of(2, 0),
                SessionType.REGULAR, "204", null, null, "salt:hash",
                createdAt.plus(Duration.ofMinutes(5)), 24.9225, 86.2225, 250);
        ReflectionTestUtils.setField(session, "id", id);
        ReflectionTestUtils.setField(session, "createdAt", createdAt);
        return session;
    }

    @Test
    void openSessionExceedingFiveHourCapAutoClosesOnStudentFetchAndAllowsNewSessionStart() {
        Instant fixedNow = Instant.parse("2026-12-12T10:35:00Z");
        AttendanceSessionService cappedService = createCappedService(fixedNow, Duration.ofHours(5));

        FacultyClass fc = buildSampleFacultyClass(10L, 1L, true);
        Instant staleCreatedAt = fixedNow.minus(Duration.ofHours(5).plusMinutes(1));
        AttendanceSession staleSession = buildOpenSession(201L, fc, staleCreatedAt);

        Instant freshCreatedAt = fixedNow.minus(Duration.ofHours(1));
        AttendanceSession freshSession = buildOpenSession(202L, fc, freshCreatedAt);

        UUID studentUserId = UUID.randomUUID();
        Student student = buildSampleStudent(30L, studentUserId, 1L, 1L, "2025-2029",
                StudentVerificationStatus.VERIFIED);
        when(studentRepository.findByUserIdWithDetails(studentUserId)).thenReturn(Optional.of(student));
        when(sessionRepository.findOpenSessionsForStudent(30L, 1L, 1L, "2025-2029"))
                .thenReturn(List.of(staleSession, freshSession));
        when(sessionRepository.saveAndFlush(any(AttendanceSession.class))).thenAnswer(inv -> inv.getArgument(0));

        List<AttendanceSessionResponse> visible = cappedService.getOpenSessionsForStudent(studentUserId);

        assertEquals(1, visible.size());
        assertEquals(202L, visible.getFirst().id());
        assertEquals(freshCreatedAt.plus(Duration.ofHours(5)), visible.getFirst().autoCloseAt());
        assertEquals(AttendanceSessionStatus.CLOSED, staleSession.getStatus());
        assertEquals(staleCreatedAt.plus(Duration.ofHours(5)), staleSession.getClosedAt());
        assertEquals(AttendanceSessionStatus.OPEN, freshSession.getStatus());

        AttendanceSession expiredClassSession = buildOpenSession(203L, fc, staleCreatedAt);
        when(facultyClassRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(fc));
        when(sessionRepository.existsByFacultyClassIdAndStatus(10L, AttendanceSessionStatus.OPEN)).thenReturn(true);
        when(sessionRepository.findByFacultyClassIdAndStatus(10L, AttendanceSessionStatus.OPEN))
                .thenReturn(List.of(expiredClassSession));

        AttendanceSessionResponse restarted = cappedService.startSession(new StartAttendanceSessionRequest(
                10L, LocalDate.of(2026, 12, 12), LocalTime.of(10, 30), LocalTime.of(11, 30),
                SessionType.REGULAR, false, "204", null, null, 5, null, null, null));

        assertEquals(AttendanceSessionStatus.CLOSED, expiredClassSession.getStatus());
        assertEquals(AttendanceSessionStatus.OPEN, restarted.status());

        when(sessionRepository.findByFacultyClassIdAndStatus(10L, AttendanceSessionStatus.OPEN))
                .thenReturn(List.of(freshSession));
        assertThrows(DuplicateResourceException.class, () -> cappedService.startSession(
                new StartAttendanceSessionRequest(
                        10L, LocalDate.of(2026, 12, 12), LocalTime.of(10, 30), LocalTime.of(11, 30),
                        SessionType.REGULAR, false, "204", null, null, 5, null, null, null)));
    }

    @Test
    void markAttendanceAndRegenerateOtpAutoCloseExpiredSessionAndSweepWorks() {
        Instant fixedNow = Instant.parse("2026-12-12T10:35:00Z");
        AttendanceSessionService cappedService = createCappedService(fixedNow, Duration.ofHours(5));

        FacultyClass fc = buildSampleFacultyClass(10L, 1L, true);
        Instant createdAt = fixedNow.minus(Duration.ofHours(6));
        AttendanceSession staleForMark = buildOpenSession(301L, fc, createdAt);

        when(sessionRepository.findByIdWithDetails(301L)).thenReturn(Optional.of(staleForMark));
        when(sessionRepository.saveAndFlush(any(AttendanceSession.class))).thenAnswer(inv -> inv.getArgument(0));

        AttendanceSessionExpiredException markEx = assertThrows(
                AttendanceSessionExpiredException.class,
                () -> cappedService.markAttendance(301L, new MarkAttendanceRequest(
                        UUID.randomUUID(), "123456", 24.9225, 86.2225, 10.0, fixedNow)));
        assertTrue(markEx.getMessage().contains("5-hour"));
        assertEquals(AttendanceSessionStatus.CLOSED, staleForMark.getStatus());
        assertEquals(createdAt.plus(Duration.ofHours(5)), staleForMark.getClosedAt());

        AttendanceSession staleForOtp = buildOpenSession(302L, fc, createdAt);
        when(sessionRepository.findByIdWithDetails(302L)).thenReturn(Optional.of(staleForOtp));

        assertThrows(AttendanceSessionExpiredException.class,
                () -> cappedService.regenerateOtp(302L, new RegenerateOtpRequest(5)));
        assertEquals(AttendanceSessionStatus.CLOSED, staleForOtp.getStatus());

        AttendanceSession staleForSweep = buildOpenSession(303L, fc, createdAt);
        when(sessionRepository.findByStatusAndCreatedAtLessThanEqual(
                AttendanceSessionStatus.OPEN, fixedNow.minus(Duration.ofHours(5))))
                .thenReturn(List.of(staleForSweep));

        assertEquals(1, cappedService.closeExpiredOpenSessions());
        assertEquals(AttendanceSessionStatus.CLOSED, staleForSweep.getStatus());
        assertEquals(createdAt.plus(Duration.ofHours(5)), staleForSweep.getClosedAt());

        assertThrows(IllegalArgumentException.class, () -> createCappedService(fixedNow, Duration.ZERO));
    }

    @Test
    void getAllSessionsExpiresStaleOpenSessionsBeforeStatusFiltering() {
        Instant fixedNow = Instant.parse("2026-12-12T10:35:00Z");
        AttendanceSessionService cappedService = createCappedService(fixedNow, Duration.ofHours(5));

        FacultyClass fc = buildSampleFacultyClass(10L, 1L, true);
        Instant staleCreatedAt = fixedNow.minus(Duration.ofHours(5));
        AttendanceSession boundaryExpired = buildOpenSession(401L, fc, staleCreatedAt);
        AttendanceSession activeSession = buildOpenSession(402L, fc, fixedNow.minus(Duration.ofHours(2)));

        when(sessionRepository.findAllWithDetails()).thenReturn(List.of(boundaryExpired, activeSession));
        when(sessionRepository.saveAndFlush(any(AttendanceSession.class))).thenAnswer(inv -> inv.getArgument(0));

        List<AttendanceSessionResponse> openOnly = cappedService.getAllSessions(
                null, null, AttendanceSessionStatus.OPEN, null, null);
        assertEquals(1, openOnly.size());
        assertEquals(402L, openOnly.getFirst().id());
        assertEquals(AttendanceSessionStatus.CLOSED, boundaryExpired.getStatus());

        List<AttendanceSessionResponse> closedOnly = cappedService.getAllSessions(
                null, null, AttendanceSessionStatus.CLOSED, null, null);
        assertEquals(1, closedOnly.size());
        assertEquals(401L, closedOnly.getFirst().id());
        assertNull(closedOnly.getFirst().autoCloseAt());
    }

    @Test
    void classAttendanceReportAndCsvAggregatePercentagesAndDailyTotals() {
        Instant fixedNow = Instant.parse("2026-12-13T11:00:00Z");
        AttendanceSessionService reportService = createCappedService(fixedNow, Duration.ofHours(5));

        FacultyClass fc = buildSampleFacultyClass(10L, 1L, true);
        UUID facultyUserId = fc.getFaculty().getUser().getId();

        AttendanceSession dec12Morning = buildOpenSession(501L, fc, Instant.parse("2026-12-12T03:30:00Z"));
        ReflectionTestUtils.setField(dec12Morning, "sessionDate", LocalDate.of(2026, 12, 12));
        dec12Morning.close(Instant.parse("2026-12-12T04:30:00Z"));

        AttendanceSession dec12Extra = new AttendanceSession(
                fc,
                null,
                LocalDate.of(2026, 12, 12),
                LocalTime.of(14, 0),
                LocalTime.of(15, 0),
                SessionType.EXTRA,
                "Room 101",
                "=SUM(A1)",
                null,
                "salt:hash",
                Instant.parse("2026-12-12T08:00:00Z"),
                24.9225,
                86.2225,
                250);
        ReflectionTestUtils.setField(dec12Extra, "id", 502L);
        ReflectionTestUtils.setField(dec12Extra, "createdAt", Instant.parse("2026-12-12T08:30:00Z"));
        dec12Extra.close(Instant.parse("2026-12-12T09:30:00Z"));

        AttendanceSession dec13Session = buildOpenSession(503L, fc, Instant.parse("2026-12-13T04:00:00Z"));
        ReflectionTestUtils.setField(dec13Session, "sessionDate", LocalDate.of(2026, 12, 13));
        dec13Session.close(Instant.parse("2026-12-13T05:00:00Z"));

        AttendanceSession dec13Live = buildOpenSession(504L, fc, Instant.parse("2026-12-13T10:30:00Z"));
        ReflectionTestUtils.setField(dec13Live, "sessionDate", LocalDate.of(2026, 12, 13));

        AttendanceSession dec11Cancelled = buildOpenSession(505L, fc, Instant.parse("2026-12-11T04:00:00Z"));
        ReflectionTestUtils.setField(dec11Cancelled, "sessionDate", LocalDate.of(2026, 12, 11));
        dec11Cancelled.cancel(Instant.parse("2026-12-11T04:10:00Z"));

        Student s1 = buildSampleStudentWithIdentity(
                21L, UUID.randomUUID(), 1L, 1L, "2025-2029", "25CS09", "25151109001", "Aarav Kumar");
        Student s2 = buildSampleStudentWithIdentity(
                22L, UUID.randomUUID(), 1L, 1L, "2025-2029", "25CS01", "25151109002", "Neha Kumari");

        AttendanceRecord r1 = AttendanceRecord.createVerifiedSubmission(
                dec12Morning, s1, AttendanceStatus.PRESENT,
                24.9225, 86.2225, 10.0, 12.0, true, true, (short) 1, Instant.parse("2026-12-12T03:40:00Z"));
        AttendanceRecord r2 = AttendanceRecord.createVerifiedSubmission(
                dec12Extra, s1, AttendanceStatus.PRESENT,
                24.9225, 86.2225, 10.0, 12.0, true, true, (short) 1, Instant.parse("2026-12-12T08:40:00Z"));
        AttendanceRecord r3 = AttendanceRecord.createVerifiedSubmission(
                dec13Session, s1, AttendanceStatus.PRESENT,
                24.9225, 86.2225, 10.0, 12.0, true, true, (short) 1, Instant.parse("2026-12-13T04:20:00Z"));
        AttendanceRecord r4 = AttendanceRecord.createVerifiedSubmission(
                dec12Morning, s2, AttendanceStatus.PRESENT,
                24.9225, 86.2225, 10.0, 12.0, true, true, (short) 1, Instant.parse("2026-12-12T03:42:00Z"));

        when(facultyClassRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(fc));
        when(sessionRepository.findByFacultyClassIdWithDetails(10L))
                .thenReturn(List.of(dec12Morning, dec12Extra, dec13Session, dec13Live, dec11Cancelled));
        when(recordRepository.findForReportByFacultyClassId(10L)).thenReturn(List.of(r1, r2, r3, r4));
        when(enrollmentRepository.findByFacultyClassIdWithDetails(10L)).thenReturn(List.of());
        when(studentRepository.findEligibleRosterForClass(1L, Set.of(1L))).thenReturn(List.of(s1, s2));

        assertThrows(AccessDeniedException.class,
                () -> reportService.getClassAttendanceReport(10L, UUID.randomUUID(), null, null));

        ClassAttendanceReportResponse report = reportService.getClassAttendanceReport(
                10L, facultyUserId, null, null);
        assertEquals(3, report.totalClasses());
        assertEquals(1, report.liveOpenClasses());
        assertEquals(2, report.eligibleStudentsCount());
        assertEquals(66.67, report.averageAttendancePercentage());
        assertEquals(1, report.belowThresholdCount());

        ClassAttendanceReportResponse.StudentRow row1 = report.students().get(0);
        ClassAttendanceReportResponse.StudentRow row2 = report.students().get(1);
        assertEquals("25151109001", row1.registrationNumber());
        assertEquals(3, row1.attendedCount());
        assertEquals(0, row1.absentCount());
        assertEquals(100.0, row1.attendancePercentage());
        assertFalse(row1.belowThreshold());

        assertEquals("25151109002", row2.registrationNumber());
        assertEquals(1, row2.attendedCount());
        assertEquals(2, row2.absentCount());
        assertEquals(33.33, row2.attendancePercentage());
        assertTrue(row2.belowThreshold());
        assertEquals("LIVE", row2.marks().getLast().state());

        assertEquals(2, report.dailySummaries().size());
        ClassAttendanceReportResponse.DailySummary dec12Summary = report.dailySummaries().get(0);
        assertEquals(LocalDate.of(2026, 12, 12), dec12Summary.date());
        assertEquals(2, dec12Summary.totalClasses());
        assertEquals(3, dec12Summary.totalStudentAttended());
        assertEquals(1, dec12Summary.totalAbsent());
        assertEquals(75.0, dec12Summary.presentPercentage());

        ClassAttendanceReportResponse.DailySummary dec13Summary = report.dailySummaries().get(1);
        assertEquals(LocalDate.of(2026, 12, 13), dec13Summary.date());
        assertEquals(1, dec13Summary.totalClasses());
        assertEquals(1, dec13Summary.totalStudentAttended());
        assertEquals(1, dec13Summary.totalAbsent());
        assertEquals(50.0, dec13Summary.presentPercentage());

        String csv = reportService.exportClassAttendanceReportCsv(10L, facultyUserId, null, null);
        assertTrue(csv.startsWith("\uFEFFe-Academics Class Attendance Report"));
        assertTrue(csv.contains("STUDENT-WISE ATTENDANCE & DATE-WISE REGISTER"));
        assertTrue(csv.contains("Registration Number,Student Name,Department,Total Classes,Attended,Absent,Pending,Present %"));
        assertTrue(csv.contains("25151109001,Aarav Kumar,CSE_AI_ML,3,3,0,0,100.00%,P,P,P,Live"));
        assertTrue(csv.contains("25151109002,Neha Kumari,CSE_AI_ML,3,1,2,0,33.33%,P,A,A,Live"));
        assertTrue(csv.contains("EACH DAY ABSENT & PRESENT SUMMARY"));
        assertTrue(csv.contains("2026-12-12,Sat,2,"));
        assertTrue(csv.contains(",4,3,1,0,75.00%"));
        assertTrue(csv.contains("TOTAL,,3,,6,4,2,0,66.67%"));
    }

    @Test
    void studentCalendarAndSummarySynthesizeMissedClosedSessionsAsAbsent() {
        Instant fixedNow = Instant.parse("2026-12-13T11:00:00Z");
        AttendanceSessionService studentService = createCappedService(fixedNow, Duration.ofHours(5));

        FacultyClass fc = buildSampleFacultyClass(10L, 1L, true);
        UUID studentUserId = UUID.randomUUID();
        Student student = buildSampleStudentWithIdentity(
                22L, studentUserId, 1L, 1L, "2025-2029", "25CS02", "25151109002", "Neha Kumari");

        AttendanceSession dec12Morning = buildOpenSession(501L, fc, Instant.parse("2026-12-12T03:30:00Z"));
        ReflectionTestUtils.setField(dec12Morning, "sessionDate", LocalDate.of(2026, 12, 12));
        dec12Morning.close(Instant.parse("2026-12-12T04:30:00Z"));

        AttendanceSession dec12Afternoon = buildOpenSession(502L, fc, Instant.parse("2026-12-12T07:30:00Z"));
        ReflectionTestUtils.setField(dec12Afternoon, "sessionDate", LocalDate.of(2026, 12, 12));
        dec12Afternoon.close(Instant.parse("2026-12-12T08:30:00Z"));

        AttendanceSession dec13Missed = buildOpenSession(503L, fc, Instant.parse("2026-12-13T04:00:00Z"));
        ReflectionTestUtils.setField(dec13Missed, "sessionDate", LocalDate.of(2026, 12, 13));
        dec13Missed.close(Instant.parse("2026-12-13T05:00:00Z"));

        AttendanceRecord dec12Present = AttendanceRecord.createVerifiedSubmission(
                dec12Morning, student, AttendanceStatus.PRESENT,
                24.9225, 86.2225, 10.0, 12.0, true, true, (short) 1, Instant.parse("2026-12-12T03:45:00Z"));

        when(studentRepository.findByUserIdWithDetails(studentUserId)).thenReturn(Optional.of(student));
        when(recordRepository.findByStudentIdWithDetails(22L)).thenReturn(List.of(dec12Present));
        when(sessionRepository.findEligibleSessionsForStudent(22L, 1L, 1L, "2025-2029"))
                .thenReturn(List.of(dec13Missed, dec12Afternoon, dec12Morning));

        List<StudentSubjectAttendanceSummaryResponse> summary =
                studentService.getStudentSubjectSummaries(studentUserId);
        assertEquals(1, summary.size());
        assertEquals(3L, summary.getFirst().totalSessionsRecorded());
        assertEquals(1L, summary.getFirst().presentCount());
        assertEquals(2L, summary.getFirst().absentCount());
        assertEquals(33.33, summary.getFirst().attendancePercentage());

        StudentAttendanceCalendarResponse calendar = studentService.getStudentAttendanceCalendar(
                studentUserId, 10L, null, null);
        assertEquals(3, calendar.totalClasses());
        assertEquals(1, calendar.attendedCount());
        assertEquals(2, calendar.absentCount());
        assertEquals(33.33, calendar.attendancePercentage());
        assertEquals(2, calendar.days().size());

        StudentAttendanceCalendarResponse.DayEntry dec12 = calendar.days().get(0);
        assertEquals(LocalDate.of(2026, 12, 12), dec12.date());
        assertEquals("PARTIAL", dec12.dayState());
        assertEquals(1, dec12.presentCount());
        assertEquals(1, dec12.absentCount());

        StudentAttendanceCalendarResponse.DayEntry dec13 = calendar.days().get(1);
        assertEquals(LocalDate.of(2026, 12, 13), dec13.date());
        assertEquals("ABSENT", dec13.dayState());
        assertEquals(0, dec13.presentCount());
        assertEquals(1, dec13.absentCount());
    }

    private FacultyClass buildSampleFacultyClass(Long classId, Long deptId, boolean openToDepartments) {
        Account facultyUser = mock(Account.class);
        lenient().when(facultyUser.getId()).thenReturn(UUID.randomUUID());
        lenient().when(facultyUser.getDisplayName()).thenReturn("Prof. Manish Kumar");
        lenient().when(facultyUser.getPrimaryEmail()).thenReturn("manish@campus.edu");

        Department dept = mock(Department.class);
        lenient().when(dept.getId()).thenReturn(deptId);
        lenient().when(dept.getCode()).thenReturn("CSE_AI_ML");
        lenient().when(dept.getName()).thenReturn("CSE (AI & ML)");

        Faculty faculty = mock(Faculty.class);
        lenient().when(faculty.getId()).thenReturn(5L);
        lenient().when(faculty.getUser()).thenReturn(facultyUser);
        lenient().when(faculty.getDepartment()).thenReturn(dept);
        lenient().when(faculty.isActive()).thenReturn(true);
        lenient().when(faculty.isVerifiedActive()).thenReturn(true);

        AcademicYear ay = mock(AcademicYear.class);
        lenient().when(ay.getId()).thenReturn(1L);
        lenient().when(ay.getLabel()).thenReturn("2025-2026");

        Semester sem = mock(Semester.class);
        lenient().when(sem.getId()).thenReturn(1L);
        lenient().when(sem.getSemesterNumber()).thenReturn((short) 1);
        lenient().when(sem.getName()).thenReturn("Semester 1");
        lenient().when(sem.getAcademicYear()).thenReturn(ay);

        FacultyClass fc = new FacultyClass(
                faculty,
                sem,
                Set.of(dept),
                "2025-2029",
                "Data Structures",
                "CS301",
                SubjectType.THEORY,
                "CL-TEST99",
                openToDepartments);
        ReflectionTestUtils.setField(fc, "id", classId);
        return fc;
    }

    private Student buildSampleStudent(
            Long studentId,
            UUID userId,
            Long deptId,
            Long semesterId,
            String batchLabel,
            StudentVerificationStatus verificationStatus) {
        Account user = mock(Account.class);
        lenient().when(user.getId()).thenReturn(userId);
        lenient().when(user.getDisplayName()).thenReturn("Student Demo");

        Department dept = mock(Department.class);
        lenient().when(dept.getId()).thenReturn(deptId);
        lenient().when(dept.getCode()).thenReturn("CSE_AI_ML");

        Semester sem = mock(Semester.class);
        lenient().when(sem.getId()).thenReturn(semesterId);

        Student student = mock(Student.class);
        lenient().when(student.getId()).thenReturn(studentId);
        lenient().when(student.getUser()).thenReturn(user);
        lenient().when(student.getDepartment()).thenReturn(dept);
        lenient().when(student.getSemester()).thenReturn(sem);
        lenient().when(student.getRollNumber()).thenReturn("25CS01");
        lenient().when(student.getRegistrationNumber()).thenReturn("25151109001");
        lenient().when(student.getBatchLabel()).thenReturn(batchLabel);
        lenient().when(student.getVerificationStatus()).thenReturn(verificationStatus);
        lenient().when(student.isActive()).thenReturn(true);
        return student;
    }

    private Student buildSampleStudentWithIdentity(
            Long studentId,
            UUID userId,
            Long deptId,
            Long semesterId,
            String batchLabel,
            String rollNumber,
            String registrationNumber,
            String displayName) {
        Student student = buildSampleStudent(
                studentId, userId, deptId, semesterId, batchLabel, StudentVerificationStatus.VERIFIED);
        lenient().when(student.getRollNumber()).thenReturn(rollNumber);
        lenient().when(student.getRegistrationNumber()).thenReturn(registrationNumber);
        lenient().when(student.getUser().getDisplayName()).thenReturn(displayName);
        lenient().when(student.getDepartment().getName()).thenReturn("CSE (AI & ML)");
        return student;
    }

    @Test
    void reconciliationVarianceReportsExtraMarkedPositiveAndUnmarkedNegative() {
        FacultyClass fc = buildSampleFacultyClass(14L, 1L, true);
        AttendanceSession session = new AttendanceSession(
                fc,
                null,
                LocalDate.of(2026, 12, 12),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                SessionType.REGULAR,
                "Room 205",
                null,
                10,
                "salt:hash",
                Instant.now().plusSeconds(300),
                24.9225,
                86.2225,
                250);
        ReflectionTestUtils.setField(session, "id", 90L);
        ReflectionTestUtils.setField(session, "createdAt", Instant.now().minusSeconds(60));

        when(sessionRepository.findByIdWithDetails(90L)).thenReturn(Optional.of(session));

        when(recordRepository.findBySessionIdWithDetails(90L)).thenReturn(List.of());
        var zeroMarked = attendanceSessionService.getReconciliation(90L);
        assertEquals(10, zeroMarked.physicalHeadcount());
        assertEquals(-10L, zeroMarked.headcountVariance());

        List<AttendanceRecord> thirteenMarked = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Student st = buildSampleStudent(200L + i, UUID.randomUUID(), 1L, 1L, "2025-2029",
                    StudentVerificationStatus.VERIFIED);
            thirteenMarked.add(AttendanceRecord.createVerifiedSubmission(
                    session, st, AttendanceStatus.PRESENT,
                    24.9225, 86.2225, 5.0, 10.0, true, true, (short) 1, Instant.now()));
        }
        Account facultyAccount = fc.getFaculty().getUser();
        for (int i = 0; i < 3; i++) {
            Student st = buildSampleStudent(220L + i, UUID.randomUUID(), 1L, 1L, "2025-2029",
                    StudentVerificationStatus.VERIFIED);
            AttendanceRecord override = AttendanceRecord.createByFacultyAction(
                    session, st, AttendanceStatus.MANUAL_OVERRIDE, facultyAccount, "Late arrival", Instant.now());
            thirteenMarked.add(override);
        }

        when(recordRepository.findBySessionIdWithDetails(90L)).thenReturn(thirteenMarked);
        var overCount = attendanceSessionService.getReconciliation(90L);
        assertEquals(10L, overCount.presentCount());
        assertEquals(3L, overCount.manualOverrideCount());
        assertEquals(10, overCount.physicalHeadcount());
        assertEquals(3L, overCount.headcountVariance());
    }

    @Test
    void overrideAndVerifyRejectClientAdminOverrideBypassAndEnforceOwnership() {
        StudentService studentService = new StudentService(
                studentRepository,
                verificationLogRepository,
                recordRepository,
                accountRepository,
                departmentRepository,
                semesterRepository,
                facultyRepository);

        UUID nonFacultyId = UUID.randomUUID();
        Account nonFaculty = mock(Account.class);
        when(nonFaculty.getId()).thenReturn(nonFacultyId);
        when(nonFaculty.getAccountStatus()).thenReturn(Account.Status.ACTIVE);

        UUID studentUserId = UUID.randomUUID();
        Account studentUser = mock(Account.class);
        when(studentUser.getId()).thenReturn(studentUserId);

        Student student = mock(Student.class);
        when(student.getUser()).thenReturn(studentUser);
        when(student.getVerificationStatus()).thenReturn(StudentVerificationStatus.PENDING);

        when(studentRepository.findByIdWithDetails(42L)).thenReturn(Optional.of(student));
        when(accountRepository.findById(nonFacultyId)).thenReturn(Optional.of(nonFaculty));
        when(facultyRepository.existsByUserIdAndActiveTrueAndVerificationStatus(
                nonFacultyId, FacultyVerificationStatus.VERIFIED)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> studentService.verifyOrReject(
                42L, new VerifyStudentRequest(nonFacultyId, true, "Bypass attempt", true), null, nonFacultyId));
        assertThrows(AccessDeniedException.class, () -> studentService.verifyOrReject(
                42L, new VerifyStudentRequest(UUID.randomUUID(), true, "Spoof attempt", false), null, nonFacultyId));

        FacultyClass fc = buildSampleFacultyClass(15L, 1L, true);
        AttendanceSession session = buildOpenSession(700L, fc, Instant.now().minusSeconds(60));
        UUID otherFacultyUserId = UUID.randomUUID();
        Account otherFaculty = mock(Account.class);
        lenient().when(otherFaculty.getId()).thenReturn(otherFacultyUserId);
        lenient().when(otherFaculty.getAccountStatus()).thenReturn(Account.Status.ACTIVE);

        Student eligibleStudent = buildSampleStudent(25L, UUID.randomUUID(), 1L, 1L, "2025-2029",
                StudentVerificationStatus.VERIFIED);

        when(sessionRepository.findByIdWithDetails(700L)).thenReturn(Optional.of(session));
        when(studentRepository.findByIdWithDetails(25L)).thenReturn(Optional.of(eligibleStudent));
        when(accountRepository.findById(otherFacultyUserId)).thenReturn(Optional.of(otherFaculty));

        assertThrows(AccessDeniedException.class, () -> attendanceSessionService.overrideAttendance(
                700L,
                new OverrideAttendanceRequest(otherFacultyUserId, 25L, AttendanceStatus.PRESENT, "Bypass", true),
                null,
                otherFacultyUserId));
        assertThrows(AccessDeniedException.class, () -> attendanceSessionService.overrideAttendance(
                700L,
                new OverrideAttendanceRequest(
                        fc.getFaculty().getUser().getId(), 25L, AttendanceStatus.PRESENT, "Spoof", false),
                null,
                otherFacultyUserId));
        assertThrows(AccessDeniedException.class, () -> attendanceSessionService.recordHeadcount(
                700L,
                new RecordHeadcountRequest(fc.getFaculty().getUser().getId(), 20),
                otherFacultyUserId));
        assertThrows(AccessDeniedException.class,
                () -> attendanceSessionService.cancelSession(700L, otherFacultyUserId));
        assertThrows(AccessDeniedException.class,
                () -> attendanceSessionService.getReconciliation(700L, otherFacultyUserId));
        assertThrows(AccessDeniedException.class,
                () -> attendanceSessionService.getSession(700L, otherFacultyUserId));

        when(facultyClassRepository.findByIdWithDetails(15L)).thenReturn(Optional.of(fc));
        assertThrows(AccessDeniedException.class, () -> attendanceSessionService.startSession(
                new StartAttendanceSessionRequest(
                        15L, LocalDate.of(2026, 12, 12), LocalTime.of(10, 0), LocalTime.of(11, 0),
                        SessionType.REGULAR, false, "204", null, null, 5, null, null, null),
                otherFacultyUserId));
    }

    @Test
    void startSessionProceedsWhenConcurrentCloseClearsOpenList() {
        FacultyClass fc = buildSampleFacultyClass(16L, 1L, true);
        when(facultyClassRepository.findByIdWithDetails(16L)).thenReturn(Optional.of(fc));
        when(sessionRepository.existsByFacultyClassIdAndStatus(16L, AttendanceSessionStatus.OPEN)).thenReturn(true);
        when(sessionRepository.findByFacultyClassIdAndStatus(16L, AttendanceSessionStatus.OPEN)).thenReturn(List.of());
        when(sessionRepository.saveAndFlush(any(AttendanceSession.class))).thenAnswer(inv -> {
            AttendanceSession s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 701L);
            return s;
        });

        AttendanceSessionResponse created = attendanceSessionService.startSession(
                new StartAttendanceSessionRequest(
                        16L, LocalDate.of(2026, 12, 12), LocalTime.of(10, 0), LocalTime.of(11, 0),
                        SessionType.REGULAR, false, "204", null, null, 5, null, null, null),
                fc.getFaculty().getUser().getId());

        assertEquals(701L, created.id());
    }

    @Test
    void allowUnverifiedLocationRequiresValidOtpAndMarksPendingVerification() {
        FacultyClass facultyClass = buildSampleFacultyClass(17L, 1L, true);
        when(facultyClassRepository.findByIdWithDetails(17L)).thenReturn(Optional.of(facultyClass));
        when(sessionRepository.existsByFacultyClassIdAndStatus(eq(17L), any())).thenReturn(false);

        AtomicReference<AttendanceSession> savedSessionRef = new AtomicReference<>();
        when(sessionRepository.saveAndFlush(any(AttendanceSession.class))).thenAnswer(inv -> {
            AttendanceSession s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 702L);
            savedSessionRef.set(s);
            return s;
        });

        AttendanceSessionResponse started = attendanceSessionService.startSession(
                new StartAttendanceSessionRequest(
                        17L, LocalDate.of(2026, 12, 12), LocalTime.of(10, 0), LocalTime.of(11, 0),
                        SessionType.REGULAR, false, "204", null, null, 5, 24.9225, 86.2225, 250));

        UUID verifiedUserId = UUID.randomUUID();
        Student verifiedStudent = buildSampleStudent(31L, verifiedUserId, 1L, 1L, "2025-2029",
                StudentVerificationStatus.VERIFIED);

        UUID secondUserId = UUID.randomUUID();
        Student secondStudent = buildSampleStudent(32L, secondUserId, 1L, 1L, "2025-2029",
                StudentVerificationStatus.VERIFIED);

        when(sessionRepository.findByIdWithDetails(702L)).thenAnswer(inv -> Optional.of(savedSessionRef.get()));
        when(studentRepository.findByUserIdWithDetails(verifiedUserId)).thenReturn(Optional.of(verifiedStudent));
        when(studentRepository.findByUserIdWithDetails(secondUserId)).thenReturn(Optional.of(secondStudent));
        when(recordRepository.existsBySessionIdAndStudentId(702L, 31L)).thenReturn(false);
        when(recordRepository.existsBySessionIdAndStudentId(702L, 32L)).thenReturn(false);
        when(otpAttemptService.getFailedAttemptCount(eq(702L), any())).thenReturn((short) 0);
        when(otpAttemptService.getMaxAttempts()).thenReturn(5);
        when(recordRepository.saveAndFlush(any(AttendanceRecord.class))).thenAnswer(inv -> {
            AttendanceRecord r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", 710L);
            return r;
        });

        // Strict mode still rejects null GPS even when OTP is valid
        assertThrows(IllegalArgumentException.class, () -> attendanceSessionService.markAttendance(
                702L,
                new MarkAttendanceRequest(verifiedUserId, started.generatedOtp(), null, null, null, null, false, null)));

        // Unverified location still validates OTP strictly
        when(otpAttemptService.recordFailedAttempt(eq(702L), eq(31L), any(Instant.class))).thenReturn((short) 1);
        assertThrows(IllegalArgumentException.class, () -> attendanceSessionService.markAttendance(
                702L,
                new MarkAttendanceRequest(verifiedUserId, "999999", null, null, null, null, true, "GPS timeout")));
        verify(otpAttemptService).recordFailedAttempt(eq(702L), eq(31L), any(Instant.class));

        // Valid OTP + null GPS with allowUnverifiedLocation=true saves PENDING_VERIFICATION
        AttendanceRecordResponse noGpsRecord = attendanceSessionService.markAttendance(
                702L,
                new MarkAttendanceRequest(verifiedUserId, started.generatedOtp(), null, null, null, null, true, null));

        assertEquals(AttendanceStatus.PENDING_VERIFICATION, noGpsRecord.status());
        assertFalse(noGpsRecord.gpsVerified());
        assertTrue(noGpsRecord.otpVerified());
        assertNull(noGpsRecord.distanceFromCampusMeters());
        assertTrue(noGpsRecord.overrideReason().startsWith("Location not verified"));

        // Valid OTP + corrupted out-of-range GPS with allowUnverifiedLocation=true logs measured distance & reason
        AttendanceRecordResponse corruptedGpsRecord = attendanceSessionService.markAttendance(
                702L,
                new MarkAttendanceRequest(
                        secondUserId,
                        started.generatedOtp(),
                        25.0000,
                        86.3000,
                        45.0,
                        Instant.now(),
                        true,
                        "Outside campus zone after 3 attempts"));

        assertEquals(AttendanceStatus.PENDING_VERIFICATION, corruptedGpsRecord.status());
        assertFalse(corruptedGpsRecord.gpsVerified());
        assertTrue(corruptedGpsRecord.otpVerified());
        assertNotNull(corruptedGpsRecord.distanceFromCampusMeters());
        assertTrue(corruptedGpsRecord.distanceFromCampusMeters() > 250.0);
        assertEquals("Location not verified (Outside campus zone after 3 attempts)",
                corruptedGpsRecord.overrideReason());
    }
}
