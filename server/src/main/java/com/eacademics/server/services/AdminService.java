package com.eacademics.server.services;

import com.eacademics.server.dto.AccountStatusRequest;
import com.eacademics.server.dto.AdminAuditLogResponse;
import com.eacademics.server.dto.AdminOverviewResponse;
import com.eacademics.server.dto.AdminResponse;
import com.eacademics.server.dto.AdminStatusRequest;
import com.eacademics.server.dto.AdminUserSummaryResponse;
import com.eacademics.server.dto.CallerAccessResponse;
import com.eacademics.server.dto.GrantAdminRequest;
import com.eacademics.server.dto.StudentResponse;
import com.eacademics.server.dto.ToggleCrRequest;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Admin;
import com.eacademics.server.entity.AdminAuditLog;
import com.eacademics.server.entity.AttendanceSession;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Profile;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.Student;
import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminService {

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
    }

    public CallerAccessResponse getCallerAccess(UUID userId) {
        Objects.requireNonNull(userId, "Caller user id is required");
        Account account = accountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + userId));

        Admin admin = adminRepository.findByUserId(userId).filter(Admin::isActive).orElse(null);
        Faculty faculty = facultyRepository.findByUserIdWithDetails(userId).filter(Faculty::isActive).orElse(null);
        Student student = studentRepository.findByUserIdWithDetails(userId).filter(Student::isActive).orElse(null);

        boolean isAdmin = admin != null;
        boolean isSuperAdmin = admin != null && admin.isSuperAdmin();
        boolean isFaculty = faculty != null;
        boolean isStudent = student != null;
        boolean isCr = student != null
                && student.getVerificationStatus() == StudentVerificationStatus.VERIFIED
                && student.isCr();

        List<String> roles = new ArrayList<>();
        if (isSuperAdmin) {
            roles.add("SUPER_ADMIN");
        }
        if (isAdmin) {
            roles.add("ADMIN");
        }
        if (isFaculty) {
            roles.add("FACULTY");
        }
        if (isCr) {
            roles.add("CR");
        }
        if (isStudent) {
            roles.add("STUDENT");
        }
        if (roles.isEmpty()) {
            roles.add("USER");
        }

        return new CallerAccessResponse(
                account.getId(),
                account.getPrimaryEmail(),
                account.getUsername(),
                account.getDisplayName(),
                isAdmin,
                isSuperAdmin,
                isFaculty,
                faculty == null ? null : faculty.getId(),
                isStudent,
                student == null ? null : student.getId(),
                student == null ? null : student.getVerificationStatus(),
                isCr,
                List.copyOf(roles));
    }

    public AdminOverviewResponse getOverview() {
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
        long activeFaculty = faculties.stream().filter(Faculty::isActive).count();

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

        Map<UUID, Admin> adminByUserId = adminRepository.findAllWithDetails(false).stream()
                .collect(Collectors.toMap(a -> a.getUser().getId(), Function.identity(), (a, b) -> a));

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
                        adminByUserId.get(account.getId()),
                        facultyByUserId.get(account.getId()),
                        studentByUserId.get(account.getId())))
                .filter(summary -> matchesRoleFilter(summary, normalizedRole))
                .filter(summary -> matchesQuery(summary, normalizedQuery))
                .toList();
    }

    public List<AdminResponse> listAdmins(boolean activeOnly) {
        return adminRepository.findAllWithDetails(activeOnly).stream()
                .map(AdminResponse::from)
                .toList();
    }

    @Transactional
    public AdminResponse grantAdmin(UUID actorUserId, GrantAdminRequest request) {
        Objects.requireNonNull(request, "GrantAdminRequest is required");
        Account actorAccount = findActiveAccount(actorUserId, "Actor");
        Admin actorAdmin = findActiveAdminByUserId(actorAccount.getId());

        boolean grantSuperAdmin = Boolean.TRUE.equals(request.superAdmin());
        if (grantSuperAdmin && !actorAdmin.isSuperAdmin()) {
            throw new IllegalArgumentException("Only a super admin can grant super admin privileges");
        }

        Account targetUser = findActiveAccount(request.userId(), "Target user");
        Admin admin = adminRepository.findByUserIdWithDetails(targetUser.getId())
                .map(existing -> {
                    if (existing.isActive()) {
                        throw new DuplicateResourceException("User already holds active admin access");
                    }
                    existing.setActive(true);
                    existing.setSuperAdmin(grantSuperAdmin);
                    existing.setAssignedBy(actorAccount);
                    existing.setNotes(request.notes());
                    return existing;
                })
                .orElseGet(() -> new Admin(targetUser, grantSuperAdmin, actorAccount, request.notes()));

        Admin saved = adminRepository.saveAndFlush(admin);
        Admin reloaded = adminRepository.findByIdWithDetails(saved.getId()).orElse(saved);

        String targetLabel = targetUser.getPrimaryEmail() != null
                ? targetUser.getPrimaryEmail()
                : targetUser.getId().toString();
        recordAudit(
                actorAccount,
                "GRANT_ADMIN",
                "ADMIN",
                reloaded.getId().toString(),
                (grantSuperAdmin ? "Granted SUPER_ADMIN to " : "Granted ADMIN to ") + targetLabel);
        return AdminResponse.from(reloaded);
    }

    @Transactional
    public AdminResponse updateAdminStatus(UUID actorUserId, Long adminId, AdminStatusRequest request) {
        Objects.requireNonNull(request, "AdminStatusRequest is required");
        if (adminId == null || adminId <= 0) {
            throw new IllegalArgumentException("Admin id must be a positive number");
        }

        Account actorAccount = findActiveAccount(actorUserId, "Actor");
        Admin actorAdmin = findActiveAdminByUserId(actorAccount.getId());
        Admin target = adminRepository.findByIdWithDetails(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin record not found with id: " + adminId));

        boolean nextActive = request.active();
        if (target.isSuperAdmin() && !actorAdmin.isSuperAdmin()) {
            throw new IllegalArgumentException("Only a super admin can modify another super admin");
        }
        if (!nextActive && target.getUser().getId().equals(actorAccount.getId())) {
            throw new IllegalArgumentException("Admins cannot revoke their own admin access");
        }
        if (!nextActive && target.isSuperAdmin() && target.isActive()
                && adminRepository.countBySuperAdminTrueAndActiveTrue() <= 1) {
            throw new IllegalArgumentException("Cannot deactivate the last active super admin");
        }

        target.setActive(nextActive);
        Admin saved = adminRepository.saveAndFlush(target);

        recordAudit(
                actorAccount,
                nextActive ? "ACTIVATE_ADMIN" : "REVOKE_ADMIN",
                "ADMIN",
                saved.getId().toString(),
                (nextActive ? "Activated admin access for " : "Revoked admin access for ")
                        + saved.getUser().getPrimaryEmail());
        return AdminResponse.from(saved);
    }

    @Transactional
    public AdminUserSummaryResponse updateAccountStatus(
            UUID actorUserId,
            UUID targetUserId,
            AccountStatusRequest request) {
        Objects.requireNonNull(request, "AccountStatusRequest is required");
        Objects.requireNonNull(targetUserId, "Target user id is required");

        Account actorAccount = findActiveAccount(actorUserId, "Actor");
        findActiveAdminByUserId(actorAccount.getId());

        Account target = accountRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + targetUserId));

        if (target.getId().equals(actorAccount.getId()) && request.status() != Account.Status.ACTIVE) {
            throw new IllegalArgumentException("Admins cannot suspend or deactivate their own account");
        }
        Admin targetAdmin = adminRepository.findByUserId(targetUserId).orElse(null);
        if (targetAdmin != null && targetAdmin.isActive() && targetAdmin.isSuperAdmin()
                && request.status() != Account.Status.ACTIVE) {
            throw new IllegalArgumentException("Cannot suspend or deactivate an active super admin account");
        }

        target.changeAccountStatus(request.status(), Instant.now());
        Account saved = accountRepository.saveAndFlush(target);

        recordAudit(
                actorAccount,
                "UPDATE_ACCOUNT_STATUS",
                "ACCOUNT",
                saved.getId().toString(),
                "Set account status to " + saved.getAccountStatus() + " for " + saved.getPrimaryEmail());

        return toUserSummary(
                saved,
                profileRepository.findById(saved.getId()).orElse(null),
                targetAdmin,
                facultyRepository.findByUserIdWithDetails(saved.getId()).orElse(null),
                studentRepository.findByUserIdWithDetails(saved.getId()).orElse(null));
    }

    @Transactional
    public StudentResponse toggleStudentCr(UUID actorUserId, Long studentId, ToggleCrRequest request) {
        Objects.requireNonNull(request, "ToggleCrRequest is required");
        if (studentId == null || studentId <= 0) {
            throw new IllegalArgumentException("Student id must be a positive number");
        }

        Account actorAccount = findActiveAccount(actorUserId, "Actor");
        findActiveAdminByUserId(actorAccount.getId());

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
                actorAccount,
                assignCr ? "GRANT_CR" : "REVOKE_CR",
                "STUDENT",
                saved.getId().toString(),
                (assignCr ? "Assigned CR permissions to " : "Removed CR permissions from ")
                        + saved.getRollNumber());
        return StudentResponse.from(saved);
    }

    public List<AdminAuditLogResponse> getAuditLogs(int limit) {
        int clamped = Math.max(1, Math.min(limit, 200));
        return auditLogRepository.findRecentWithActor(PageRequest.of(0, clamped)).stream()
                .map(AdminAuditLogResponse::from)
                .toList();
    }

    private void recordAudit(Account actor, String action, String targetType, String targetId, String summary) {
        auditLogRepository.save(new AdminAuditLog(actor, action, targetType, targetId, summary));
    }

    private Admin findActiveAdminByUserId(UUID userId) {
        Admin admin = adminRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Active admin privileges are required"));
        if (!admin.isActive()) {
            throw new IllegalArgumentException("Admin privileges for this account have been revoked");
        }
        return admin;
    }

    private Account findActiveAccount(UUID userId, String label) {
        Objects.requireNonNull(userId, label + " user id is required");
        Account account = accountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(label + " account not found with id: " + userId));
        if (account.getAccountStatus() != Account.Status.ACTIVE) {
            throw new IllegalArgumentException(label + " account is not active");
        }
        return account;
    }

    private static AdminUserSummaryResponse toUserSummary(
            Account account,
            Profile profile,
            Admin admin,
            Faculty faculty,
            Student student) {
        boolean isAdmin = admin != null && admin.isActive();
        boolean isSuperAdmin = isAdmin && admin.isSuperAdmin();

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
                isAdmin,
                isSuperAdmin,
                admin == null ? null : admin.getId(),
                faculty != null,
                faculty == null ? null : faculty.getId(),
                faculty == null ? null : faculty.getDepartment().getCode(),
                faculty != null && faculty.isActive(),
                student != null,
                student == null ? null : student.getId(),
                student == null ? null : student.getRollNumber(),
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
            case "ADMIN" -> u.admin();
            case "FACULTY" -> u.faculty();
            case "STUDENT" -> u.student();
            case "PENDING_STUDENT" -> u.student() && u.studentVerificationStatus() == StudentVerificationStatus.PENDING;
            case "CR" -> u.student() && u.cr();
            case "UNASSIGNED" -> !u.admin() && !u.faculty() && !u.student();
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
                || contains(u.collegeName(), q)
                || contains(u.branch(), q)
                || contains(u.facultyDepartmentCode(), q)
                || contains(u.studentDepartmentCode(), q);
    }

    private static boolean contains(String field, String q) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(q);
    }
}
