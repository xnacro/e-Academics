package com.eacademics.server;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.eacademics.server.dto.admin.AdminAuthResponse;
import com.eacademics.server.dto.admin.AdminLoginRequest;
import com.eacademics.server.dto.admin.AdminStatusRequest;
import com.eacademics.server.dto.admin.GrantAdminRequest;
import com.eacademics.server.dto.admin.ResetAdminPasswordRequest;
import com.eacademics.server.dto.admin.ToggleCrRequest;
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
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.AttendanceStatus;
import com.eacademics.server.enums.FacultyVerificationStatus;
import com.eacademics.server.enums.SessionType;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.enums.SubjectType;
import com.eacademics.server.repository.AcademicYearRepository;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.AttendanceRecordRepository;
import com.eacademics.server.repository.AttendanceSessionRepository;
import com.eacademics.server.repository.DepartmentRepository;
import com.eacademics.server.repository.FacultyClassRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.ProfileRepository;
import com.eacademics.server.repository.SemesterRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.repository.TimetableSlotRepository;
import com.eacademics.server.repository.admin.AdminAuditLogRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import com.eacademics.server.services.AuthService;
import com.eacademics.server.services.JwtTokenService;
import com.eacademics.server.services.admin.AdminAuthService;
import com.eacademics.server.services.admin.AdminService;
import jakarta.servlet.Filter;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("google")
@TestPropertySource(properties = {
        "GOOGLE_CLIENT_ID=test-google-client-id",
        "GOOGLE_CLIENT_SECRET=test-google-client-secret",
        "JWT_SECRET_BASE64=ZWNhbXB1cy10ZXN0LWp3dC1zZWNyZXQta2V5LTMyYnk=",
        "spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.minimum-idle=1"
})
@Transactional
class AdminWorkflowTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private AuthService authService;

    @Autowired
    private AdminAuthService adminAuthService;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private AdminRepository adminRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private AcademicYearRepository academicYearRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private FacultyRepository facultyRepository;

    @Autowired
    private FacultyClassRepository facultyClassRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private AttendanceSessionRepository attendanceSessionRepository;

    @Autowired
    private AttendanceRecordRepository attendanceRecordRepository;

    @Autowired
    private TimetableSlotRepository timetableSlotRepository;

    private final ObjectMapper json = new ObjectMapper();

    private final Pbkdf2PasswordEncoder passwordEncoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    @Test
    void isolatedAdminAndCampusTokensEnforceStrictPrivilegeBoundaries() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String sharedEmail = "shared." + suffix + "@example.com";

        Account campusUser = authService.createAccount(sharedEmail, "Campus Member");
        accountRepository.flush();

        // Notice: standalone Admin can share the same email address without colliding with users.accounts
        String adminSecret = "OperatorPass#1234";
        Admin standardAdmin = adminRepository.saveAndFlush(new Admin(
                sharedEmail,
                "Standard Operator",
                passwordEncoder.encode(adminSecret),
                false,
                null,
                "Test standard admin"));

        Admin superAdmin = adminRepository.findFirstBySuperAdminTrueOrderByCreatedAtAsc()
                .orElseGet(() -> adminRepository.saveAndFlush(new Admin(
                        "super." + suffix + "@example.com",
                        "Test Super Admin",
                        passwordEncoder.encode("SuperPass#5678"),
                        true,
                        null,
                        "Test super admin")));

        String campusToken = jwtTokenService.issueAccessToken(campusUser);
        String superToken = jwtTokenService.issueAdminToken(superAdmin);

        // Credential login issues Admin-scoped JWT cleanly
        AdminAuthResponse loginResult = adminAuthService.login(new AdminLoginRequest(sharedEmail, adminSecret));
        assertNotNull(loginResult.accessToken());
        assertFalse(loginResult.admin().superAdmin());
        String stdAdminToken = loginResult.accessToken();

        // Campus user can access public profile & campus-context APIs, NEVER /api/admin/** or faculty/admin routes
        mockMvc.perform(get("/api/account/profile")
                        .header("Authorization", "Bearer " + campusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(campusUser.getId().toString()));

        mockMvc.perform(get("/api/account/campus-context")
                        .header("Authorization", "Bearer " + campusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.userId").value(campusUser.getId().toString()));

        mockMvc.perform(get("/api/students")
                        .header("Authorization", "Bearer " + campusToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/students/by-user/" + UUID.randomUUID())
                        .header("Authorization", "Bearer " + campusToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/attendance-sessions")
                        .header("Authorization", "Bearer " + campusToken)
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + campusToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + campusToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + campusToken)
                        .contentType("application/json")
                        .content("{\"code\":\"TEST\",\"name\":\"Test Dept\"}"))
                .andExpect(status().isForbidden());

        // Standard admin can use /api/admin/me and /api/admin/overview, but CANNOT access /api/admin/admins/** or /api/account/profile
        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + stdAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.superAdmin").value(false));

        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + stdAdminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/admins")
                        .header("Authorization", "Bearer " + stdAdminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/admins")
                        .header("Authorization", "Bearer " + stdAdminToken)
                        .contentType("application/json")
                        .content("{\"loginId\":\"other@campus.edu\",\"displayName\":\"Other\",\"password\":\"StrongPass123\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/account/profile")
                        .header("Authorization", "Bearer " + stdAdminToken))
                .andExpect(status().isForbidden());

        // Super Admin can manage normal admins on /api/admin/admins/**
        mockMvc.perform(get("/api/admin/admins")
                        .header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/admins")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType("application/json")
                        .content("{\"loginId\":\"ops." + suffix
                                + "@campus.edu\",\"displayName\":\"Ops Admin\",\"password\":\"StrongPass#999\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.superAdmin").value(false))
                .andExpect(jsonPath("$.active").value(true));

        // Suspended Campus account & revoked Admin operator tokens are immediately rejected (401)
        campusUser.changeAccountStatus(Account.Status.SUSPENDED, Instant.now());
        accountRepository.saveAndFlush(campusUser);
        mockMvc.perform(get("/api/account/profile")
                        .header("Authorization", "Bearer " + campusToken))
                .andExpect(status().isUnauthorized());

        standardAdmin.setActive(false);
        adminRepository.saveAndFlush(standardAdmin);
        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + stdAdminToken))
                .andExpect(status().isUnauthorized());

        // CORS preflight works cleanly across /api/**
        mockMvc.perform(options("/api/admin/students/1/cr")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "PATCH")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void governanceGuardsProtectSuperAdminAndRejectInvalidLoginOrPendingCr() {
        AdminRepository mockAdminRepo = Mockito.mock(AdminRepository.class);
        AdminAuditLogRepository mockAuditRepo = Mockito.mock(AdminAuditLogRepository.class);
        StudentRepository mockStudentRepo = Mockito.mock(StudentRepository.class);

        AdminService service = new AdminService(
                mockAdminRepo,
                mockAuditRepo,
                Mockito.mock(AccountRepository.class),
                Mockito.mock(ProfileRepository.class),
                Mockito.mock(DepartmentRepository.class),
                Mockito.mock(AcademicYearRepository.class),
                Mockito.mock(SemesterRepository.class),
                Mockito.mock(FacultyRepository.class),
                mockStudentRepo,
                Mockito.mock(FacultyClassRepository.class),
                Mockito.mock(AttendanceSessionRepository.class));

        AdminAuthService mockAuthService = new AdminAuthService(
                mockAdminRepo,
                mockAuditRepo,
                jwtTokenService);

        UUID superId = UUID.randomUUID();
        Admin superAdmin = new Admin("super@campus.edu", "Super", passwordEncoder.encode("SuperPass#1234"), true, null, null);
        ReflectionTestUtils.setField(superAdmin, "id", superId);

        UUID standardId = UUID.randomUUID();
        Admin standardAdmin = new Admin("std@campus.edu", "Std Admin", passwordEncoder.encode("StdPass#1234"), false, superAdmin, null);
        ReflectionTestUtils.setField(standardAdmin, "id", standardId);

        Mockito.when(mockAdminRepo.findByLoginIdIgnoreCase("std@campus.edu")).thenReturn(Optional.of(standardAdmin));
        assertThrows(BadCredentialsException.class,
                () -> mockAuthService.login(new AdminLoginRequest("std@campus.edu", "WrongPassword!")));

        Mockito.when(mockAdminRepo.findById(superId)).thenReturn(Optional.of(superAdmin));
        Mockito.when(mockAdminRepo.findByIdWithDetails(superId)).thenReturn(Optional.of(superAdmin));
        Mockito.when(mockAdminRepo.findById(standardId)).thenReturn(Optional.of(standardAdmin));

        // Super Admin cannot be revoked or password-rotated through admin API
        assertThrows(IllegalArgumentException.class,
                () -> service.updateAdminStatus(superId, superId, new AdminStatusRequest(false)));
        assertThrows(IllegalArgumentException.class,
                () -> service.resetAdminPassword(superId, superId, new ResetAdminPasswordRequest("AnotherPass123")));

        // Standard admin cannot list, grant, suspend, or reset other admins
        assertThrows(AccessDeniedException.class, () -> service.listAdmins(standardId, false));
        assertThrows(AccessDeniedException.class,
                () -> service.grantAdmin(standardId, new GrantAdminRequest("x@campus.edu", "X", "Password1234", null)));

        // Pending student cannot be granted CR permissions
        Student pendingStudent = Mockito.mock(Student.class);
        Mockito.when(pendingStudent.isActive()).thenReturn(true);
        Mockito.when(pendingStudent.getVerificationStatus()).thenReturn(StudentVerificationStatus.PENDING);
        Mockito.when(mockStudentRepo.findByIdWithDetails(77L)).thenReturn(Optional.of(pendingStudent));

        IllegalArgumentException crErr = assertThrows(IllegalArgumentException.class,
                () -> service.toggleStudentCr(superId, 77L, new ToggleCrRequest(true)));
        assertTrue(crErr.getMessage().contains("VERIFIED"));
    }

    @Test
    void pendingFacultyRequestHasZeroPrivilegeUntilAdminApproves() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Account applicant = authService.createAccount("prof." + suffix + "@example.com", "Dr. Applicant");
        accountRepository.flush();

        Department department = departmentRepository.saveAndFlush(
                new Department("FC_" + suffix.toUpperCase(), "Faculty Check Dept " + suffix, "Test Department"));
        Admin superAdmin = adminRepository.findFirstBySuperAdminTrueOrderByCreatedAtAsc()
                .orElseGet(() -> adminRepository.saveAndFlush(new Admin(
                        "super." + suffix + "@example.com",
                        "Super Admin",
                        passwordEncoder.encode("SuperPass#5678"),
                        true,
                        null,
                        "Test")));

        String applicantToken = jwtTokenService.issueAccessToken(applicant);
        String adminToken = jwtTokenService.issueAdminToken(superAdmin);

        String responseBody = mockMvc.perform(post("/api/faculty/request")
                        .header("Authorization", "Bearer " + applicantToken)
                        .contentType("application/json")
                        .content("{\"departmentId\":" + department.getId()
                                + ",\"employeeCode\":\"EMP-" + suffix.toUpperCase()
                                + "\",\"designation\":\"Assistant Professor\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        Long facultyId = new tools.jackson.databind.ObjectMapper().readTree(responseBody).get("id").asLong();

        // Context shows the pending request, but every faculty API MUST reject with 403 while PENDING.
        mockMvc.perform(get("/api/account/campus-context")
                        .header("Authorization", "Bearer " + applicantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.faculty.verificationStatus").value("PENDING"));

        mockMvc.perform(get("/api/students")
                        .header("Authorization", "Bearer " + applicantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/faculty-classes")
                        .header("Authorization", "Bearer " + applicantToken)
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/attendance-sessions")
                        .header("Authorization", "Bearer " + applicantToken)
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());

        // Campus applicant cannot self-approve via admin verify route.
        mockMvc.perform(patch("/api/admin/faculty/" + facultyId + "/verify")
                        .header("Authorization", "Bearer " + applicantToken)
                        .contentType("application/json")
                        .content("{\"approved\":true,\"remarks\":\"Self\"}"))
                .andExpect(status().isForbidden());

        // Admin Overview and Faculty list both reflect the pending request before approval.
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingFaculty").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/faculty?activeOnly=false")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + facultyId + ")].verificationStatus").value("PENDING"));

        mockMvc.perform(patch("/api/admin/faculty/" + facultyId + "/verify")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json")
                        .content("{\"approved\":true,\"remarks\":\"ID verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value(FacultyVerificationStatus.VERIFIED.name()));

        // Verified faculty immediately gains ROLE_FACULTY access cleanly.
        mockMvc.perform(get("/api/students")
                        .header("Authorization", "Bearer " + applicantToken))
                .andExpect(status().isOk());
    }

    @Test
    void facultyAnalyticsReportCsvAndStudentCalendarEndpointsWorkThroughMvc() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Admin admin = adminRepository.findFirstBySuperAdminTrueOrderByCreatedAtAsc()
                .orElseGet(() -> adminRepository.saveAndFlush(new Admin(
                        "rep." + suffix.toLowerCase() + "@example.com",
                        "Report Admin",
                        passwordEncoder.encode("AdminPass#1234"),
                        true,
                        null,
                        "Test")));

        Department dept = departmentRepository.saveAndFlush(
                new Department("RP_" + suffix, "Report Dept " + suffix, "Test Department"));
        AcademicYear year = academicYearRepository.saveAndFlush(
                new AcademicYear("2031-2032", LocalDate.of(2031, 7, 1), LocalDate.of(2032, 6, 30)));
        Semester sem = semesterRepository.saveAndFlush(
                new Semester(year, (short) 3, "Sem 3 " + suffix, LocalDate.of(2031, 7, 1), LocalDate.of(2031, 12, 31)));

        Account facultyAccount = authService.createAccount("fac." + suffix.toLowerCase() + "@example.com", "Prof. Demo");
        Account studentAccount = authService.createAccount("stu." + suffix.toLowerCase() + "@example.com", "Student Demo");
        accountRepository.flush();

        Faculty faculty = facultyRepository.saveAndFlush(
                new Faculty(facultyAccount, dept, "FEMP-" + suffix, "Assistant Professor", admin));
        Student student = new Student(studentAccount, dept, sem, "RP25-" + suffix, null, "2025-2029");
        student.verify(facultyAccount, Instant.now());
        studentRepository.saveAndFlush(student);

        FacultyClass fc = facultyClassRepository.saveAndFlush(new FacultyClass(
                faculty,
                sem,
                Set.of(dept),
                "2025-2029",
                "OOPs Using Java",
                "CS501",
                SubjectType.THEORY,
                "CL-RPT" + suffix.substring(0, 4),
                true));

        AttendanceSession session = new AttendanceSession(
                fc,
                null,
                LocalDate.of(2026, 12, 10),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                SessionType.REGULAR,
                "Room 201",
                "Inheritance",
                null,
                "salt:hash",
                Instant.now().plusSeconds(300),
                24.9225,
                86.2225,
                250);
        session.close(Instant.now());
        attendanceSessionRepository.saveAndFlush(session);

        AttendanceSession sessionDec12 = new AttendanceSession(
                fc,
                null,
                LocalDate.of(2026, 12, 12),
                LocalTime.of(14, 0),
                LocalTime.of(15, 0),
                SessionType.EXTRA,
                "Lab 1",
                "Interfaces",
                null,
                "salt:hash",
                Instant.now().plusSeconds(300),
                24.9225,
                86.2225,
                250);
        sessionDec12.close(Instant.now());
        attendanceSessionRepository.saveAndFlush(sessionDec12);

        attendanceRecordRepository.saveAndFlush(AttendanceRecord.createVerifiedSubmission(
                sessionDec12, student, AttendanceStatus.PRESENT,
                24.9225, 86.2225, 10.0, 12.0, true, true, (short) 1, Instant.now()));

        String facultyToken = jwtTokenService.issueAccessToken(facultyAccount);
        String studentToken = jwtTokenService.issueAccessToken(studentAccount);

        mockMvc.perform(get("/api/faculty-classes/" + fc.getId() + "/attendance-report")
                        .param("fromDate", "2026-12-01")
                        .param("toDate", "2026-12-12")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClasses").value(2))
                .andExpect(jsonPath("$.eligibleStudentsCount").value(1))
                .andExpect(jsonPath("$.students[0].attendedCount").value(1))
                .andExpect(jsonPath("$.students[0].absentCount").value(1));

        mockMvc.perform(get("/api/faculty-classes/" + fc.getId() + "/attendance-report/export")
                        .param("fromDate", "2026-12-01")
                        .param("toDate", "2026-12-12")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attendance-sessions/student-calendar/" + studentAccount.getId())
                        .param("facultyClassId", String.valueOf(fc.getId()))
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attendedCount").value(1))
                .andExpect(jsonPath("$.absentCount").value(1))
                .andExpect(jsonPath("$.days[0].dayState").value("ABSENT"))
                .andExpect(jsonPath("$.days[1].dayState").value("PRESENT"));

        mockMvc.perform(get("/api/attendance-sessions/" + sessionDec12.getId() + "/records")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sessionId").value(sessionDec12.getId()))
                .andExpect(jsonPath("$[0].status").value("PRESENT"));

        mockMvc.perform(get("/api/attendance-sessions/" + sessionDec12.getId() + "/records")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/attendance-sessions/" + sessionDec12.getId() + "/sheet")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.presentCount").value(1));

        mockMvc.perform(get("/api/attendance-sessions/" + sessionDec12.getId() + "/reconciliation")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.presentCount").value(1));

        mockMvc.perform(get("/api/attendance-sessions")
                        .param("facultyId", String.valueOf(faculty.getId()))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attendance-sessions/reports")
                        .param("facultyClassId", String.valueOf(fc.getId()))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attendance-sessions/export")
                        .param("facultyClassId", String.valueOf(fc.getId()))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attendance-sessions/for-student/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attendance-sessions/student-history/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attendance-sessions/student-summary/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/faculty-classes")
                        .param("facultyId", String.valueOf(faculty.getId()))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/faculty-classes/" + fc.getId() + "/students")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/faculty-classes/for-student/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/students")
                        .param("departmentId", String.valueOf(dept.getId()))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/students/by-user/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/departments")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/semesters")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/academic-years/current")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/timetable-slots")
                        .param("facultyId", String.valueOf(faculty.getId()))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/timetable-slots/for-student/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/account/campus-context")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attendance-sessions/99999999/records")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        mockMvc.perform(get("/api/attendance-sessions/18/nonexistent-endpoint")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void crCanRecordHeadcountWhileCrossFacultyOverrideAndExportAreBlocked() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Admin admin = adminRepository.findFirstBySuperAdminTrueOrderByCreatedAtAsc()
                .orElseGet(() -> adminRepository.saveAndFlush(new Admin(
                        "sec." + suffix.toLowerCase() + "@example.com",
                        "Sec Admin",
                        passwordEncoder.encode("AdminPass#1234"),
                        true,
                        null,
                        "Test")));

        Department dept = departmentRepository.saveAndFlush(
                new Department("SC_" + suffix, "Sec Dept " + suffix, "Test Department"));
        AcademicYear year = academicYearRepository.saveAndFlush(
                new AcademicYear("2033-2034", LocalDate.of(2033, 7, 1), LocalDate.of(2034, 6, 30)));
        Semester sem = semesterRepository.saveAndFlush(
                new Semester(year, (short) 4, "Sem 4 " + suffix, LocalDate.of(2033, 7, 1), LocalDate.of(2033, 12, 31)));

        Account ownerAccount = authService.createAccount("owner." + suffix.toLowerCase() + "@example.com", "Owner Prof");
        Account otherAccount = authService.createAccount("other." + suffix.toLowerCase() + "@example.com", "Other Prof");
        Account crAccount = authService.createAccount("cr." + suffix.toLowerCase() + "@example.com", "CR Student");
        accountRepository.flush();

        Faculty ownerFaculty = facultyRepository.saveAndFlush(
                new Faculty(ownerAccount, dept, "OWN-" + suffix, "Professor", admin));
        facultyRepository.saveAndFlush(
                new Faculty(otherAccount, dept, "OTH-" + suffix, "Assistant Professor", admin));

        Student crStudent = new Student(crAccount, dept, sem, "CR25-" + suffix, null, "2025-2029");
        crStudent.verify(ownerAccount, Instant.now());
        crStudent.setCr(true);
        studentRepository.saveAndFlush(crStudent);

        FacultyClass fc = facultyClassRepository.saveAndFlush(new FacultyClass(
                ownerFaculty,
                sem,
                Set.of(dept),
                "2025-2029",
                "Operating Systems",
                "CS502",
                SubjectType.THEORY,
                "CL-SEC" + suffix.substring(0, 4),
                true));

        AttendanceSession openSession = attendanceSessionRepository.saveAndFlush(new AttendanceSession(
                fc,
                null,
                LocalDate.of(2026, 12, 12),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                SessionType.REGULAR,
                "Room 101",
                null,
                null,
                "salt:hash",
                Instant.now().plusSeconds(300),
                24.9225,
                86.2225,
                250));

        String crToken = jwtTokenService.issueAccessToken(crAccount);
        String otherFacultyToken = jwtTokenService.issueAccessToken(otherAccount);

        // Authorized CR can record headcount for their class
        mockMvc.perform(patch("/api/attendance-sessions/" + openSession.getId() + "/headcount")
                        .header("Authorization", "Bearer " + crToken)
                        .contentType("application/json")
                        .content("{\"actorUserId\":\"" + crAccount.getId() + "\",\"physicalHeadcount\":42}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.physicalHeadcount").value(42));

        // CR cannot spoof another actorUserId or close sessions
        mockMvc.perform(patch("/api/attendance-sessions/" + openSession.getId() + "/headcount")
                        .header("Authorization", "Bearer " + crToken)
                        .contentType("application/json")
                        .content("{\"actorUserId\":\"" + ownerAccount.getId() + "\",\"physicalHeadcount\":10}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/attendance-sessions/" + openSession.getId() + "/close")
                        .header("Authorization", "Bearer " + crToken)
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());

        // Another faculty member cannot use adminOverride=true to override or export another faculty's class
        mockMvc.perform(post("/api/attendance-sessions/" + openSession.getId() + "/override")
                        .header("Authorization", "Bearer " + otherFacultyToken)
                        .contentType("application/json")
                        .content("{\"actorUserId\":\"" + otherAccount.getId()
                                + "\",\"studentId\":" + crStudent.getId()
                                + ",\"status\":\"PRESENT\",\"reason\":\"Bypass\",\"adminOverride\":true}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/attendance-sessions/export")
                        .param("facultyClassId", String.valueOf(fc.getId()))
                        .header("Authorization", "Bearer " + otherFacultyToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Invalid login returns structured ApiError JSON (401)
        mockMvc.perform(post("/api/account/login")
                        .contentType("application/json")
                        .content("{\"email\":\"nobody." + suffix.toLowerCase() + "@example.com\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void fullHttpApiWorkflowEnforcesIsolationAndUnverifiedLocationReview() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Admin admin = adminRepository.findFirstBySuperAdminTrueOrderByCreatedAtAsc()
                .orElseGet(() -> adminRepository.saveAndFlush(new Admin(
                        "e2e." + suffix.toLowerCase() + "@example.com",
                        "E2E Admin",
                        passwordEncoder.encode("AdminPass#1234"),
                        true,
                        null,
                        "Test")));

        Department dept = departmentRepository.saveAndFlush(
                new Department("E2E_" + suffix, "E2E Dept " + suffix, "Integration Department"));
        AcademicYear year = academicYearRepository.saveAndFlush(
                new AcademicYear("2034-2035", LocalDate.of(2034, 7, 1), LocalDate.of(2035, 6, 30)));
        Semester sem = semesterRepository.saveAndFlush(
                new Semester(year, (short) 5, "Sem 5 " + suffix, LocalDate.of(2034, 7, 1), LocalDate.of(2034, 12, 31)));

        Account ownerAccount = authService.createAccount("e2e.owner." + suffix.toLowerCase() + "@example.com", "E2E Owner");
        Account otherFacAccount = authService.createAccount("e2e.other." + suffix.toLowerCase() + "@example.com", "E2E Other");
        Account studentAccount = authService.createAccount("e2e.stud." + suffix.toLowerCase() + "@example.com", "E2E Student");
        Account secondStudAccount = authService.createAccount("e2e.stud2." + suffix.toLowerCase() + "@example.com", "E2E Student 2");
        accountRepository.flush();

        Faculty ownerFaculty = facultyRepository.saveAndFlush(
                new Faculty(ownerAccount, dept, "E2EO-" + suffix, "Professor", admin));
        facultyRepository.saveAndFlush(
                new Faculty(otherFacAccount, dept, "E2EF-" + suffix, "Assistant Professor", admin));

        Student student = new Student(studentAccount, dept, sem, "E2E25-" + suffix, "2501" + suffix, "2025-2029");
        student.verify(ownerAccount, Instant.now());
        studentRepository.saveAndFlush(student);

        Student secondStudent = new Student(secondStudAccount, dept, sem, "E2E26-" + suffix, "2502" + suffix, "2025-2029");
        secondStudent.verify(ownerAccount, Instant.now());
        studentRepository.saveAndFlush(secondStudent);

        FacultyClass fc = facultyClassRepository.saveAndFlush(new FacultyClass(
                ownerFaculty,
                sem,
                Set.of(dept),
                "2025-2029",
                "Computer Networks",
                "CS505",
                SubjectType.THEORY,
                "CL-NET" + suffix.substring(0, 4),
                true));

        TimetableSlot slot = timetableSlotRepository.saveAndFlush(new TimetableSlot(
                fc, DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(11, 0), "Lab 5"));

        String adminToken = jwtTokenService.issueAdminToken(admin);
        String ownerToken = jwtTokenService.issueAccessToken(ownerAccount);
        String otherFacultyToken = jwtTokenService.issueAccessToken(otherFacAccount);
        String studentToken = jwtTokenService.issueAccessToken(studentAccount);

        // Start session via HTTP as owner faculty -> captures real OTP
        var startRes = mockMvc.perform(post("/api/attendance-sessions")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "facultyClassId": %d,
                                  "scheduledStart": "10:00",
                                  "scheduledEnd": "11:00",
                                  "sessionType": "REGULAR",
                                  "addToRoutine": false,
                                  "roomLabel": "Room 301",
                                  "otpValidityMinutes": 5
                                }
                                """.formatted(fc.getId())))
                .andExpect(status().isCreated())
                .andReturn();

        var startTree = json.readTree(startRes.getResponse().getContentAsString());
        long sessionId = startTree.get("id").asLong();
        String liveOtp = startTree.get("generatedOtp").asText();

        // Student cannot access global faculty-classes, timetable-slots, or raw session endpoint
        mockMvc.perform(get("/api/faculty-classes").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/faculty-classes/" + fc.getId()).header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/timetable-slots").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/attendance-sessions/" + sessionId).header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Student CAN access all own-scoped read endpoints
        mockMvc.perform(get("/api/account/campus-context").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/departments").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/semesters").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/faculty-classes/for-student/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/timetable-slots/for-student/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attendance-sessions/for-student/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attendance-sessions/student-history/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attendance-sessions/student-summary/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attendance-sessions/student-calendar/" + studentAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        // Student CANNOT view another student's endpoints
        mockMvc.perform(get("/api/attendance-sessions/student-history/" + secondStudAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/attendance-sessions/student-calendar/" + secondStudAccount.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Other faculty cannot view/modify owner faculty's class, slot, or session
        mockMvc.perform(get("/api/attendance-sessions/" + sessionId)
                        .header("Authorization", "Bearer " + otherFacultyToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/faculty-classes/" + fc.getId())
                        .header("Authorization", "Bearer " + otherFacultyToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/faculty-classes/" + fc.getId() + "/students")
                        .header("Authorization", "Bearer " + otherFacultyToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/faculty-classes/" + fc.getId() + "/status")
                        .header("Authorization", "Bearer " + otherFacultyToken)
                        .contentType("application/json")
                        .content("{\"active\":false}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/timetable-slots/" + slot.getId() + "/status")
                        .header("Authorization", "Bearer " + otherFacultyToken)
                        .contentType("application/json")
                        .content("{\"active\":false}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/timetable-slots")
                        .header("Authorization", "Bearer " + otherFacultyToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "facultyClassId": %d,
                                  "dayOfWeek": "TUESDAY",
                                  "startTime": "12:00",
                                  "endTime": "13:00",
                                  "roomLabel": "Hijacked"
                                }
                                """.formatted(fc.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/faculty-classes")
                        .header("Authorization", "Bearer " + otherFacultyToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "facultyId": %d,
                                  "semesterId": %d,
                                  "departmentIds": [%d],
                                  "subjectName": "Unauthorized Class",
                                  "subjectType": "THEORY"
                                }
                                """.formatted(ownerFaculty.getId(), sem.getId(), dept.getId())))
                .andExpect(status().isForbidden());

        // Student marks attendance using 3-retry unverified-location fallback via HTTP
        mockMvc.perform(post("/api/attendance-sessions/" + sessionId + "/mark")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "studentUserId": "%s",
                                  "otp": "%s",
                                  "allowUnverifiedLocation": true,
                                  "locationFailureReason": "GPS unavailable after 3 attempts"
                                }
                                """.formatted(studentAccount.getId(), liveOtp)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"))
                .andExpect(jsonPath("$.gpsVerified").value(false))
                .andExpect(jsonPath("$.otpVerified").value(true))
                .andExpect(jsonPath("$.overrideReason").value("Location not verified (GPS unavailable after 3 attempts)"));

        // Owner faculty views records, sheet, report, CSV export, and approves student to PRESENT
        mockMvc.perform(get("/api/attendance-sessions/" + sessionId + "/records")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING_VERIFICATION"))
                .andExpect(jsonPath("$[0].gpsVerified").value(false));
        mockMvc.perform(get("/api/attendance-sessions/" + sessionId + "/sheet")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingVerificationCount").value(1));
        mockMvc.perform(get("/api/faculty-classes/" + fc.getId() + "/attendance-report")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/faculty-classes/" + fc.getId() + "/attendance-report/export")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/attendance-sessions/" + sessionId + "/override")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "actorUserId": "%s",
                                  "studentId": %d,
                                  "status": "PRESENT",
                                  "reason": "Verified physically in class"
                                }
                                """.formatted(ownerAccount.getId(), student.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PRESENT"));

        // Admin console overview & scoped admin reads succeed cleanly
        mockMvc.perform(get("/api/admin/overview").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/faculty-classes").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/timetable-slots").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attendance-sessions/" + sessionId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void standardAdminCanChangeOwnPasswordEndToEnd() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String loginId = "selfpwd." + suffix + "@campus.edu";
        String initialSecret = "OldPass#1234";
        String rotatedSecret = "NewPass#5678";

        adminRepository.saveAndFlush(new Admin(
                loginId,
                "Self Password Admin",
                passwordEncoder.encode(initialSecret),
                false,
                null,
                "Self-service password test"));

        Admin superAdmin = adminRepository.findFirstBySuperAdminTrueOrderByCreatedAtAsc()
                .orElseGet(() -> adminRepository.saveAndFlush(new Admin(
                        "super.pwd." + suffix + "@campus.edu",
                        "Super Admin",
                        passwordEncoder.encode("SuperPass#9999"),
                        true,
                        null,
                        "Super")));

        AdminAuthResponse loginBefore = adminAuthService.login(new AdminLoginRequest(loginId, initialSecret));
        String stdToken = loginBefore.accessToken();
        String superToken = jwtTokenService.issueAdminToken(superAdmin);

        // Wrong current password returns 400 (never 401 so active session isn't logged out)
        mockMvc.perform(patch("/api/admin/me/password")
                        .header("Authorization", "Bearer " + stdToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "currentPassword": "WrongOldPassword",
                                  "newPassword": "%s"
                                }
                                """.formatted(rotatedSecret)))
                .andExpect(status().isBadRequest());

        // Super Admin password cannot be mutated via API (remains env-managed)
        mockMvc.perform(patch("/api/admin/me/password")
                        .header("Authorization", "Bearer " + superToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "currentPassword": "SuperPass#9999",
                                  "newPassword": "NewSuperPass#9999"
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Standard admin changes own password cleanly (204)
        mockMvc.perform(patch("/api/admin/me/password")
                        .header("Authorization", "Bearer " + stdToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "currentPassword": "%s",
                                  "newPassword": "%s"
                                }
                                """.formatted(initialSecret, rotatedSecret)))
                .andExpect(status().isNoContent());

        // Old password now fails; new password signs in cleanly
        assertThrows(BadCredentialsException.class,
                () -> adminAuthService.login(new AdminLoginRequest(loginId, initialSecret)));
        AdminAuthResponse loginAfter = adminAuthService.login(new AdminLoginRequest(loginId, rotatedSecret));
        assertNotNull(loginAfter.accessToken());

        // Reusing the same password as current is rejected
        mockMvc.perform(patch("/api/admin/me/password")
                        .header("Authorization", "Bearer " + loginAfter.accessToken())
                        .contentType("application/json")
                        .content("""
                                {
                                  "currentPassword": "%s",
                                  "newPassword": "%s"
                                }
                                """.formatted(rotatedSecret, rotatedSecret)))
                .andExpect(status().isBadRequest());

        // Campus user cannot invoke /api/admin/me/password
        Account campusUser = authService.createAccount("campus." + suffix + "@example.com", "Campus User");
        accountRepository.flush();
        String campusToken = jwtTokenService.issueAccessToken(campusUser);
        mockMvc.perform(patch("/api/admin/me/password")
                        .header("Authorization", "Bearer " + campusToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "currentPassword": "Anything123",
                                  "newPassword": "UpdatedPass#123"
                                }
                                """))
                .andExpect(status().isForbidden());
    }
}
