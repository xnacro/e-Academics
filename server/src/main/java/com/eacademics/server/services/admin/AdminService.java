package com.eacademics.server.services.admin;

import com.eacademics.server.dto.FacultyResponse;
import com.eacademics.server.dto.StudentResponse;
import com.eacademics.server.dto.admin.AccountStatusRequest;
import com.eacademics.server.dto.admin.AdminAuditLogResponse;
import com.eacademics.server.dto.admin.AdminCallerResponse;
import com.eacademics.server.dto.admin.AdminOverviewResponse;
import com.eacademics.server.dto.admin.AdminResponse;
import com.eacademics.server.dto.admin.AdminStatusRequest;
import com.eacademics.server.dto.admin.AdminUserSummaryResponse;
import com.eacademics.server.dto.admin.ChangeAdminPasswordRequest;
import com.eacademics.server.dto.admin.GrantAdminRequest;
import com.eacademics.server.dto.admin.ResetAdminPasswordRequest;
import com.eacademics.server.dto.admin.ToggleCrRequest;
import com.eacademics.server.dto.admin.VerifyFacultyRequest;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.AttendanceSession;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Profile;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.Student;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.entity.admin.AdminAuditLog;
import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.enums.FacultyVerificationStatus;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.AcademicYearRepository;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.AttendanceSessionRepository;
import com.eacademics.server.repository.DepartmentRepository;
import com.eacademics.server.repository.FacultyClassRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.ProfileRepository;
import com.eacademics.server.repository.SemesterRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.repository.admin.AdminAuditLogRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import com.eacademics.server.services.AttendanceSessionService;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Governance, operator provisioning, and oversight service for the Admin Console.
 */
@Service
@Transactional(readOnly = true)
public class AdminService {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;

    private final AdminRepository adminRepository;
    private final AdminAuditLogRepository auditLogRepository;
    private final AccountRepository accountRepository;
    private final ProfileRepository profileRepository;
    private final DepartmentRepository departmentRepository;
    private final AcademicYearRepository academicYearRepository;
    private final SemesterRepository semesterRepository;
    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final FacultyClassRepository facultyClassRepository;
    private final AttendanceSessionRepository attendanceSessionRepository;
    private final AttendanceSessionService attendanceSessionService;
    private final Pbkdf2PasswordEncoder passwordEncoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    public AdminService(
            AdminRepository adminRepository,
            AdminAuditLogRepository auditLogRepository,
            AccountRepository accountRepository,
            ProfileRepository profileRepository,
            DepartmentRepository departmentRepository,
            AcademicYearRepository academicYearRepository,
            SemesterRepository semesterRepository,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            FacultyClassRepository facultyClassRepository,
            AttendanceSessionRepository attendanceSessionRepository) {
        this(
                adminRepository,
                auditLogRepository,
                accountRepository,
                profileRepository,
                departmentRepository,
                academicYearRepository,
                semesterRepository,
                facultyRepository,
                studentRepository,
                facultyClassRepository,
                attendanceSessionRepository,
                null);
    }

    @Autowired
    public AdminService(
            AdminRepository adminRepository,
            AdminAuditLogRepository auditLogRepository,
            AccountRepository accountRepository,
            ProfileRepository profileRepository,
            DepartmentRepository departmentRepository,
            AcademicYearRepository academicYearRepository,
            SemesterRepository semesterRepository,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            FacultyClassRepository facultyClassRepository,
            AttendanceSessionRepository attendanceSessionRepository,
            AttendanceSessionService attendanceSessionService) {
        this.adminRepository = adminRepository;
        this.auditLogRepository = auditLogRepository;
        this.accountRepository = accountRepository;
        this.profileRepository = profileRepository;
        this.departmentRepository = departmentRepository;
        this.academicYearRepository = academicYearRepository;
        this.semesterRepository = semesterRepository;
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.facultyClassRepository = facultyClassRepository;
        this.attendanceSessionRepository = attendanceSessionRepository;
        this.attendanceSessionService = attendanceSessionService;
    }

    public AdminCallerResponse getCallerAccess(UUID adminId) {
        Admin admin = findActiveAdmin(adminId);
        return AdminCallerResponse.from(admin);
    }

    @Transactional
    public AdminOverviewResponse getOverview() {
        if (attendanceSessionService != null) {
            attendanceSessionService.closeExpiredOpenSessions();
        }
        List<Account> accounts = accountRepository.findAll();
        long totalAccounts = accounts.size();
        long activeAccounts = accounts.stream()
                .filter(a -> a.getAccountStatus() == Account.Status.ACTIVE)
                .count();

        long activeAdmins = adminRepository.findAllWithDetails(true).size();

        List<Department> departments = departmentRepository.findAll();
        long totalDepartments = departments.size();
        long activeDepartments = departments.stream().filter(Department::isActive).count();

        long totalAcademicYears = academicYearRepository.count();

        List<Semester> semesters = semesterRepository.findAll();
        long totalSemesters = semesters.size();
        long activeSemesters = semesters.stream().filter(Semester::isActive).count();

        List<Faculty> faculties = facultyRepository.findAllWithDetails(false);
        long totalFaculty = faculties.size();
        long activeFaculty = faculties.stream().filter(Faculty::isVerifiedActive).count();
        long pendingFaculty = faculties.stream()
                .filter(f -> f.isActive() && f.getVerificationStatus() == FacultyVerificationStatus.PENDING)
                .count();

        List<Student> students = studentRepository.findFilteredWithDetails(null, null, null, false);
        long totalStudents = students.size();
        long verifiedStudents = students.stream()
                .filter(s -> s.getVerificationStatus() == StudentVerificationStatus.VERIFIED && s.isActive())
                .count();
        long pendingStudents = students.stream()
                .filter(s -> s.getVerificationStatus() == StudentVerificationStatus.PENDING && s.isActive())
                .count();

        long activeClasses = facultyClassRepository.findAll().stream()
                .filter(FacultyClass::isActive)
                .count();

        long openSessions = attendanceSessionRepository.findAll().stream()
                .filter(s -> s.getStatus() == AttendanceSessionStatus.OPEN)
                .count();

        return new AdminOverviewResponse(
                totalAccounts,
                activeAccounts,
                activeAdmins,
                totalDepartments,
                activeDepartments,
                totalAcademicYears,
                totalSemesters,
                activeSemesters,
                totalFaculty,
                activeFaculty,
                pendingFaculty,
                totalStudents,
                verifiedStudents,
                pendingStudents,
                activeClasses,
                openSessions);
    }

    public List<AdminUserSummaryResponse> listUsers(String query, String roleFilter) {
        List<Account> allAccounts = accountRepository.findAllByOrderByCreatedAtDesc();

        Map<UUID, Profile> profileByUserId = profileRepository.findAll().stream()
                .collect(Collectors.toMap(Profile::getUserId, Function.identity(), (a, b) -> a));

        Map<UUID, Faculty> facultyByUserId = facultyRepository.findAllWithDetails(false).stream()
                .collect(Collectors.toMap(f -> f.getUser().getId(), Function.identity(), (a, b) -> a));

        Map<UUID, Student> studentByUserId = studentRepository.findFilteredWithDetails(null, null, null, false)
                .stream()
                .collect(Collectors.toMap(s -> s.getUser().getId(), Function.identity(), (a, b) -> a));

        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String normalizedRole = roleFilter == null || roleFilter.isBlank()
                ? "ALL"
                : roleFilter.trim().toUpperCase(Locale.ROOT);

        return allAccounts.stream()
                .map(account -> toUserSummary(
                        account,
                        profileByUserId.get(account.getId()),
                        facultyByUserId.get(account.getId()),
                        studentByUserId.get(account.getId())))
                .filter(summary -> matchesRoleFilter(summary, normalizedRole))
                .filter(summary -> matchesQuery(summary, normalizedQuery))
                .toList();
    }

    public List<AdminResponse> listAdmins(UUID actorAdminId, boolean activeOnly) {
        requireSuperAdmin(actorAdminId, "Only the Super Admin can view the administrator list");
        return adminRepository.findAllWithDetails(activeOnly).stream()
                .filter(admin -> !admin.isSuperAdmin())
                .map(AdminResponse::from)
                .toList();
    }

    @Transactional
    public AdminResponse grantAdmin(UUID actorAdminId, GrantAdminRequest request) {
        Objects.requireNonNull(request, "GrantAdminRequest is required");
        Admin actorAdmin = requireSuperAdmin(actorAdminId, "Only the Super Admin can create administrator accounts");

        String loginId = Admin.normalizeLoginId(request.loginId());
        if (adminRepository.existsByLoginIdIgnoreCase(loginId)) {
            throw new DuplicateResourceException("An admin account already exists for login ID: " + loginId);
        }

        String rawPassword = validateRawPassword(request.password());
        String passwordHash = passwordEncoder.encode(rawPassword);

        // Standard admins only; Super Admin is provisioned exclusively from server config.
        Admin created = new Admin(
                loginId,
                request.displayName(),
                passwordHash,
                false,
                actorAdmin,
                request.notes());

        Admin saved = adminRepository.saveAndFlush(created);
        Admin reloaded = adminRepository.findByIdWithDetails(saved.getId()).orElse(saved);

        recordAudit(
                actorAdmin,
                "GRANT_ADMIN",
                "ADMIN",
                reloaded.getId().toString(),
                "Created admin " + reloaded.getLoginId());
        return AdminResponse.from(reloaded);
    }

    @Transactional
    public AdminResponse updateAdminStatus(UUID actorAdminId, UUID targetAdminId, AdminStatusRequest request) {
        Objects.requireNonNull(request, "AdminStatusRequest is required");
        Objects.requireNonNull(targetAdminId, "Target admin id is required");

        Admin actorAdmin = requireSuperAdmin(actorAdminId, "Only the Super Admin can change administrator status");
        Admin target = adminRepository.findByIdWithDetails(targetAdminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin record not found with id: " + targetAdminId));

        if (target.isSuperAdmin()) {
            throw new IllegalArgumentException(
                    "Super Admin status is controlled by server configuration and cannot be modified");
        }
        if (target.getId().equals(actorAdmin.getId())) {
            throw new IllegalArgumentException("Super Admin cannot revoke their own access");
        }

        boolean nextActive = request.active();
        target.setActive(nextActive);
        Admin saved = adminRepository.saveAndFlush(target);

        recordAudit(
                actorAdmin,
                nextActive ? "ACTIVATE_ADMIN" : "REVOKE_ADMIN",
                "ADMIN",
                saved.getId().toString(),
                (nextActive ? "Activated admin access for " : "Revoked admin access for ") + saved.getLoginId());
        return AdminResponse.from(saved);
    }

    @Transactional
    public AdminResponse resetAdminPassword(
            UUID actorAdminId,
            UUID targetAdminId,
            ResetAdminPasswordRequest request) {
        Objects.requireNonNull(request, "ResetAdminPasswordRequest is required");
        Objects.requireNonNull(targetAdminId, "Target admin id is required");

        Admin actorAdmin = requireSuperAdmin(actorAdminId, "Only the Super Admin can reset administrator passwords");
        Admin target = adminRepository.findByIdWithDetails(targetAdminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin record not found with id: " + targetAdminId));

        if (target.isSuperAdmin()) {
            throw new IllegalArgumentException(
                    "Super Admin password can only be rotated through encrypted server configuration");
        }

        String rawPassword = validateRawPassword(request.password());
        target.setPasswordHash(passwordEncoder.encode(rawPassword));
        Admin saved = adminRepository.saveAndFlush(target);

        recordAudit(
                actorAdmin,
                "RESET_ADMIN_PASSWORD",
                "ADMIN",
                saved.getId().toString(),
                "Reset password for " + saved.getLoginId());
        return AdminResponse.from(saved);
    }

    @Transactional
    public void changeOwnPassword(UUID actorAdminId, ChangeAdminPasswordRequest request) {
        Objects.requireNonNull(request, "ChangeAdminPasswordRequest is required");
        Admin actor = findActiveAdmin(actorAdminId);
        if (actor.isSuperAdmin()) {
            throw new IllegalArgumentException(
                    "Super Admin password can only be rotated through encrypted server configuration");
        }
        if (request.currentPassword() == null || request.currentPassword().isBlank()
                || !passwordEncoder.matches(request.currentPassword(), actor.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        String newRawPassword = validateRawPassword(request.newPassword());
        if (passwordEncoder.matches(newRawPassword, actor.getPasswordHash())) {
            throw new IllegalArgumentException("New password must be different from your current password");
        }

        actor.setPasswordHash(passwordEncoder.encode(newRawPassword));
        adminRepository.saveAndFlush(actor);

        recordAudit(
                actor,
                "CHANGE_OWN_PASSWORD",
                "ADMIN",
                actor.getId().toString(),
                "Changed password for " + actor.getLoginId());
    }

    @Transactional
    public AdminUserSummaryResponse updateAccountStatus(
            UUID actorAdminId,
            UUID targetUserId,
            AccountStatusRequest request) {
        Objects.requireNonNull(request, "AccountStatusRequest is required");
        Objects.requireNonNull(targetUserId, "Target user id is required");

        Admin actorAdmin = findActiveAdmin(actorAdminId);
        Account target = accountRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + targetUserId));

        target.changeAccountStatus(request.status(), Instant.now());
        Account saved = accountRepository.saveAndFlush(target);

        recordAudit(
                actorAdmin,
                "UPDATE_ACCOUNT_STATUS",
                "ACCOUNT",
                saved.getId().toString(),
                "Set account status to " + saved.getAccountStatus() + " for " + saved.getPrimaryEmail());

        return toUserSummary(
                saved,
                profileRepository.findById(saved.getId()).orElse(null),
                facultyRepository.findByUserIdWithDetails(saved.getId()).orElse(null),
                studentRepository.findByUserIdWithDetails(saved.getId()).orElse(null));
    }

    @Transactional
    public StudentResponse toggleStudentCr(UUID actorAdminId, Long studentId, ToggleCrRequest request) {
        Objects.requireNonNull(request, "ToggleCrRequest is required");
        if (studentId == null || studentId <= 0) {
            throw new IllegalArgumentException("Student id must be a positive number");
        }

        Admin actorAdmin = findActiveAdmin(actorAdminId);
        Student student = studentRepository.findByIdWithDetails(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + studentId));

        boolean assignCr = request.cr();
        if (assignCr) {
            if (!student.isActive()) {
                throw new IllegalArgumentException("Cannot grant CR permissions to an inactive student");
            }
            if (student.getVerificationStatus() != StudentVerificationStatus.VERIFIED) {
                throw new IllegalArgumentException("Student must be VERIFIED before assigning CR permissions");
            }
        }

        student.setCr(assignCr);
        Student saved = studentRepository.saveAndFlush(student);

        recordAudit(
                actorAdmin,
                assignCr ? "GRANT_CR" : "REVOKE_CR",
                "STUDENT",
                saved.getId().toString(),
                (assignCr ? "Assigned CR permissions to " : "Removed CR permissions from ") + saved.getRollNumber());
        return StudentResponse.from(saved);
    }

    @Transactional
    public FacultyResponse verifyFaculty(UUID actorAdminId, Long facultyId, VerifyFacultyRequest request) {
        Objects.requireNonNull(request, "VerifyFacultyRequest is required");
        if (facultyId == null || facultyId <= 0) {
            throw new IllegalArgumentException("Faculty id must be a positive number");
        }
        Admin actorAdmin = findActiveAdmin(actorAdminId);
        Faculty faculty = facultyRepository.findByIdWithDetails(facultyId)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty request not found with id: " + facultyId));

        boolean approved = Boolean.TRUE.equals(request.approved());
        Instant now = Instant.now();
        if (approved) {
            faculty.verifyByAdmin(actorAdmin, now, request.remarks());
        } else {
            faculty.rejectByAdmin(actorAdmin, now, request.remarks());
        }
        Faculty saved = facultyRepository.saveAndFlush(faculty);
        recordAudit(
                actorAdmin,
                approved ? "FACULTY_VERIFIED" : "FACULTY_REJECTED",
                "FACULTY",
                saved.getId().toString(),
                (approved ? "Approved faculty access for " : "Rejected faculty request for ")
                        + saved.getUser().getPrimaryEmail() + " (" + saved.getEmployeeCode() + ")");
        return FacultyResponse.from(saved);
    }

    public List<AdminAuditLogResponse> getAuditLogs(int limit) {
        int clamped = Math.max(1, Math.min(limit, 200));
        return auditLogRepository.findRecentWithActor(PageRequest.of(0, clamped)).stream()
                .map(AdminAuditLogResponse::from)
                .toList();
    }

    private void recordAudit(Admin actor, String action, String targetType, String targetId, String summary) {
        auditLogRepository.save(new AdminAuditLog(actor, action, targetType, targetId, summary));
    }

    private Admin findActiveAdmin(UUID adminId) {
        if (adminId == null) {
            throw new IllegalArgumentException("Admin id is required");
        }
        Admin admin = adminRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin account not found with id: " + adminId));
        if (!admin.isActive()) {
            throw new AccessDeniedException("Admin privileges for this operator have been revoked");
        }
        return admin;
    }

    private Admin requireSuperAdmin(UUID adminId, String errorMessage) {
        Admin actor = findActiveAdmin(adminId);
        if (!actor.isSuperAdmin()) {
            throw new AccessDeniedException(errorMessage);
        }
        return actor;
    }

    private static String validateRawPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }
        if (rawPassword.length() < MIN_PASSWORD_LENGTH || rawPassword.length() > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Password must be between " + MIN_PASSWORD_LENGTH + " and " + MAX_PASSWORD_LENGTH + " characters");
        }
        return rawPassword;
    }

    private static AdminUserSummaryResponse toUserSummary(
            Account account,
            Profile profile,
            Faculty faculty,
            Student student) {
        return new AdminUserSummaryResponse(
                account.getId(),
                account.getPrimaryEmail(),
                account.isEmailVerified(),
                account.getUsername(),
                account.getDisplayName(),
                account.getAccountStatus(),
                profile == null ? null : profile.getCollegeName(),
                profile == null ? null : profile.getBranch(),
                profile == null ? null : profile.getPhoneNumber(),
                profile == null ? null : profile.getAvatarUrl(),
                faculty != null,
                faculty == null ? null : faculty.getId(),
                faculty == null ? null : faculty.getDepartment().getCode(),
                faculty != null && faculty.isActive(),
                faculty == null ? null : faculty.getVerificationStatus(),
                student != null,
                student == null ? null : student.getId(),
                student == null ? null : student.getRollNumber(),
                student == null ? null : student.getRegistrationNumber(),
                student == null ? null : student.getBatchLabel(),
                student == null ? null : student.getDepartment().getCode(),
                student == null ? null : student.getVerificationStatus(),
                student != null && student.isCr(),
                student != null && student.isActive(),
                account.getCreatedAt(),
                account.getLastLoginAt());
    }

    private static boolean matchesRoleFilter(AdminUserSummaryResponse u, String role) {
        return switch (role) {
            case "ALL" -> true;
            case "FACULTY" -> u.faculty();
            case "PENDING_FACULTY" -> u.faculty() && u.facultyVerificationStatus() == FacultyVerificationStatus.PENDING;
            case "STUDENT" -> u.student();
            case "PENDING_STUDENT" -> u.student() && u.studentVerificationStatus() == StudentVerificationStatus.PENDING;
            case "CR" -> u.student() && u.cr();
            case "UNASSIGNED" -> !u.faculty() && !u.student();
            default -> true;
        };
    }

    private static boolean matchesQuery(AdminUserSummaryResponse u, String q) {
        if (q.isEmpty()) {
            return true;
        }
        return contains(u.email(), q)
                || contains(u.username(), q)
                || contains(u.displayName(), q)
                || contains(u.studentRollNumber(), q)
                || contains(u.studentRegistrationNumber(), q)
                || contains(u.collegeName(), q)
                || contains(u.branch(), q)
                || contains(u.facultyDepartmentCode(), q)
                || contains(u.studentDepartmentCode(), q);
    }

    private static boolean contains(String field, String q) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(q);
    }
}
