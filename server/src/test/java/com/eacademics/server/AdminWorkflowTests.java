package com.eacademics.server;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.eacademics.server.dto.AdminStatusRequest;
import com.eacademics.server.dto.GrantAdminRequest;
import com.eacademics.server.dto.ToggleCrRequest;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Admin;
import com.eacademics.server.entity.Student;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.repository.AcademicYearRepository;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.AdminAuditLogRepository;
import com.eacademics.server.repository.AdminRepository;
import com.eacademics.server.repository.AttendanceSessionRepository;
import com.eacademics.server.repository.DepartmentRepository;
import com.eacademics.server.repository.FacultyClassRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.ProfileRepository;
import com.eacademics.server.repository.SemesterRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.services.AdminService;
import com.eacademics.server.services.AuthService;
import com.eacademics.server.services.JwtTokenService;
import jakarta.servlet.Filter;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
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
        "GOOGLE_CLIENT_SECRET=test-google-client-secret"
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
    private JwtTokenService jwtTokenService;

    @Autowired
    private AdminRepository adminRepository;

    @Autowired
    private AccountRepository accountRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    @Test
    void rbacEnforcesAdminRoleAndAllowsCorsAcrossApiEndpoints() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Account regularUser = authService.createAccount("regular." + suffix + "@example.com", "Regular User");
        Account adminUser = authService.createAccount("admin." + suffix + "@example.com", "Campus Admin");
        accountRepository.flush();

        adminRepository.saveAndFlush(new Admin(adminUser, true, null, "Test admin"));

        String regularToken = jwtTokenService.issueAccessToken(regularUser);
        String adminToken = jwtTokenService.issueAccessToken(adminUser);

        // Regular authenticated user can query /api/admin/me and sees admin=false
        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + regularToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value(false))
                .andExpect(jsonPath("$.superAdmin").value(false));

        // Regular user is forbidden from /api/admin/overview and /api/departments mutations
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + regularToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + regularToken)
                        .contentType("application/json")
                        .content("{\"code\":\"TEST\",\"name\":\"Test Dept\"}"))
                .andExpect(status().isForbidden());

        // Admin user accesses /api/admin/me and /api/admin/overview with 200 OK
        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value(true))
                .andExpect(jsonPath("$.superAdmin").value(true));

        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeAdmins").isNumber());

        // Suspended account JWT is rejected immediately with 401
        regularUser.changeAccountStatus(Account.Status.SUSPENDED, Instant.now());
        accountRepository.saveAndFlush(regularUser);
        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + regularToken))
                .andExpect(status().isUnauthorized());

        // CORS preflight allows PATCH across /api/**
        mockMvc.perform(options("/api/admin/students/1/cr")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "PATCH")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void governanceGuardsProtectLastSuperAdminAndVerifyStudentBeforeCr() {
        AdminRepository mockAdminRepo = Mockito.mock(AdminRepository.class);
        AdminAuditLogRepository mockAuditRepo = Mockito.mock(AdminAuditLogRepository.class);
        AccountRepository mockAccountRepo = Mockito.mock(AccountRepository.class);
        StudentRepository mockStudentRepo = Mockito.mock(StudentRepository.class);

        AdminService service = new AdminService(
                mockAdminRepo,
                mockAuditRepo,
                mockAccountRepo,
                Mockito.mock(ProfileRepository.class),
                Mockito.mock(DepartmentRepository.class),
                Mockito.mock(AcademicYearRepository.class),
                Mockito.mock(SemesterRepository.class),
                Mockito.mock(FacultyRepository.class),
                mockStudentRepo,
                Mockito.mock(FacultyClassRepository.class),
                Mockito.mock(AttendanceSessionRepository.class));

        UUID superId = UUID.randomUUID();
        Account superAcc = new Account("super@campus.edu", "Super");
        ReflectionTestUtils.setField(superAcc, "id", superId);

        Admin superAdmin = new Admin(superAcc, true, null, null);
        ReflectionTestUtils.setField(superAdmin, "id", 1L);

        UUID standardAdminId = UUID.randomUUID();
        Account standardAcc = new Account("stdadmin@campus.edu", "Std Admin");
        ReflectionTestUtils.setField(standardAcc, "id", standardAdminId);
        Admin standardAdmin = new Admin(standardAcc, false, superAcc, null);
        ReflectionTestUtils.setField(standardAdmin, "id", 2L);

        // Self-revocation is blocked
        Mockito.when(mockAccountRepo.findById(superId)).thenReturn(Optional.of(superAcc));
        Mockito.when(mockAdminRepo.findByUserId(superId)).thenReturn(Optional.of(superAdmin));
        Mockito.when(mockAdminRepo.findByIdWithDetails(1L)).thenReturn(Optional.of(superAdmin));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateAdminStatus(superId, 1L, new AdminStatusRequest(false)));

        // Non-super admin cannot grant superAdmin
        Mockito.when(mockAccountRepo.findById(standardAdminId)).thenReturn(Optional.of(standardAcc));
        Mockito.when(mockAdminRepo.findByUserId(standardAdminId)).thenReturn(Optional.of(standardAdmin));
        UUID candidateId = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,
                () -> service.grantAdmin(standardAdminId, new GrantAdminRequest(candidateId, true, "escalate")));

        // Pending student cannot be granted CR permissions
        Student pendingStudent = Mockito.mock(Student.class);
        Mockito.when(pendingStudent.isActive()).thenReturn(true);
        Mockito.when(pendingStudent.getVerificationStatus()).thenReturn(StudentVerificationStatus.PENDING);
        Mockito.when(mockStudentRepo.findByIdWithDetails(77L)).thenReturn(Optional.of(pendingStudent));

        IllegalArgumentException crErr = assertThrows(IllegalArgumentException.class,
                () -> service.toggleStudentCr(superId, 77L, new ToggleCrRequest(true)));
        assertTrue(crErr.getMessage().contains("VERIFIED"));
    }
}
