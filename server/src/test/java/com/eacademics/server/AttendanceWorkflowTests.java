package com.eacademics.server;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.eacademics.server.dto.AttendanceRecordResponse;
import com.eacademics.server.dto.AttendanceSessionResponse;
import com.eacademics.server.dto.MarkAttendanceRequest;
import com.eacademics.server.dto.StartAttendanceSessionRequest;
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
import com.eacademics.server.enums.AttendanceStatus;
import com.eacademics.server.enums.FacultyVerificationStatus;
import com.eacademics.server.enums.SessionType;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.enums.SubjectType;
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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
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
}
