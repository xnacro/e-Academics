package com.eacademics.server.services;

import com.eacademics.server.dto.CreateStudentRequest;
import com.eacademics.server.dto.StudentResponse;
import com.eacademics.server.dto.StudentVerificationLogResponse;
import com.eacademics.server.dto.UpdateStudentRequest;
import com.eacademics.server.dto.VerifyStudentRequest;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.Student;
import com.eacademics.server.entity.StudentVerificationLog;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.ActorRole;
import com.eacademics.server.enums.FacultyVerificationStatus;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.AttendanceRecordRepository;
import com.eacademics.server.repository.DepartmentRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.SemesterRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.repository.StudentVerificationLogRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StudentService {

    private final StudentRepository studentRepository;
    private final StudentVerificationLogRepository verificationLogRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final AccountRepository accountRepository;
    private final DepartmentRepository departmentRepository;
    private final SemesterRepository semesterRepository;
    private final FacultyRepository facultyRepository;
    private final AdminRepository adminRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public StudentService(
            StudentRepository studentRepository,
            StudentVerificationLogRepository verificationLogRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            AccountRepository accountRepository,
            DepartmentRepository departmentRepository,
            SemesterRepository semesterRepository,
            FacultyRepository facultyRepository,
            AdminRepository adminRepository) {
        this.studentRepository = studentRepository;
        this.verificationLogRepository = verificationLogRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.accountRepository = accountRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.facultyRepository = facultyRepository;
        this.adminRepository = adminRepository;
    }

    public StudentService(
            StudentRepository studentRepository,
            StudentVerificationLogRepository verificationLogRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            AccountRepository accountRepository,
            DepartmentRepository departmentRepository,
            SemesterRepository semesterRepository,
            FacultyRepository facultyRepository) {
        this(
                studentRepository,
                verificationLogRepository,
                attendanceRecordRepository,
                accountRepository,
                departmentRepository,
                semesterRepository,
                facultyRepository,
                null);
    }

    @Transactional
    public StudentResponse submitEnrollment(CreateStudentRequest request) {
        Objects.requireNonNull(request, "CreateStudentRequest is required");
        Account user = findActiveAccount(request.userId(), "User");

        if (facultyRepository.existsByUserId(user.getId())) {
            throw new DuplicateResourceException("Account is already assigned as faculty and cannot enroll as student");
        }
        if (studentRepository.existsByUserId(user.getId())) {
            throw new DuplicateResourceException("Student profile already exists for user: " + user.getId());
        }

        Department department = findActiveDepartment(request.departmentId());
        Semester semester = findActiveSemester(request.semesterId());
        Student student = new Student(
                user,
                department,
                semester,
                request.rollNumber(),
                request.registrationNumber(),
                request.batchLabel());

        if (studentRepository.existsByRollNumberIgnoreCase(student.getRollNumber())) {
            throw new DuplicateResourceException("Roll number already exists: " + student.getRollNumber());
        }
        if (student.getRegistrationNumber() != null
                && studentRepository.existsByRegistrationNumberIgnoreCase(student.getRegistrationNumber())) {
            throw new DuplicateResourceException(
                    "Registration number already exists: " + student.getRegistrationNumber());
        }

        Student saved = studentRepository.saveAndFlush(student);
        recordLog(saved, "SUBMITTED", null, saved.getVerificationStatus(), user, ActorRole.STUDENT,
                "Student enrollment submitted for verification");
        return StudentResponse.from(saved);
    }

    public List<StudentResponse> getAll(
            Long departmentId,
            Long semesterId,
            StudentVerificationStatus status,
            boolean activeOnly) {
        if (departmentId != null) {
            if (departmentId <= 0) {
                throw new IllegalArgumentException("Department id must be a positive number");
            }
            if (!departmentRepository.existsById(departmentId)) {
                throw new ResourceNotFoundException("Department not found with id: " + departmentId);
            }
        }
        if (semesterId != null) {
            if (semesterId <= 0) {
                throw new IllegalArgumentException("Semester id must be a positive number");
            }
            if (!semesterRepository.existsById(semesterId)) {
                throw new ResourceNotFoundException("Semester not found with id: " + semesterId);
            }
        }

        return studentRepository.findFilteredWithDetails(departmentId, semesterId, status, activeOnly)
                .stream()
                .map(StudentResponse::from)
                .toList();
    }

    public StudentResponse getById(Long id) {
        return StudentResponse.from(findStudentOrThrow(id));
    }

    public StudentResponse getByUserId(UUID userId) {
        Objects.requireNonNull(userId, "User id is required");
        Student student = studentRepository.findByUserIdWithDetails(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
        return StudentResponse.from(student);
    }

    @Transactional
    public StudentResponse updatePending(Long id, UpdateStudentRequest request) {
        Objects.requireNonNull(request, "UpdateStudentRequest is required");
        Student student = findStudentOrThrow(id);
        if (student.getVerificationStatus() == StudentVerificationStatus.VERIFIED) {
            throw new IllegalArgumentException("Verified student department and roll number are permanently locked");
        }

        Department department = findActiveDepartment(request.departmentId());
        Semester semester = findActiveSemester(request.semesterId());
        String candidateRoll = Student.normalizeRollNumber(request.rollNumber());
        if (studentRepository.existsByRollNumberIgnoreCaseAndIdNot(candidateRoll, id)) {
            throw new DuplicateResourceException("Roll number already exists: " + candidateRoll);
        }
        String candidateReg = Student.normalizeRegistrationNumber(request.registrationNumber());
        if (candidateReg != null && studentRepository.existsByRegistrationNumberIgnoreCaseAndIdNot(candidateReg, id)) {
            throw new DuplicateResourceException("Registration number already exists: " + candidateReg);
        }

        StudentVerificationStatus fromStatus = student.getVerificationStatus();
        student.updatePendingDetails(department, semester, candidateRoll, candidateReg, request.batchLabel());
        Student saved = studentRepository.saveAndFlush(student);

        if (fromStatus == StudentVerificationStatus.REJECTED) {
            recordLog(saved, "RESUBMITTED", fromStatus, saved.getVerificationStatus(),
                    saved.getUser(), ActorRole.STUDENT, "Student updated details and resubmitted");
        }
        return StudentResponse.from(saved);
    }

    @Transactional
    public StudentResponse verifyOrReject(Long id, VerifyStudentRequest request) {
        return verifyOrReject(id, request, null);
    }

    @Transactional
    public StudentResponse verifyOrReject(Long id, VerifyStudentRequest request, UUID actorAdminId) {
        return verifyOrReject(id, request, actorAdminId, null);
    }

    @Transactional
    public StudentResponse verifyOrReject(
            Long id,
            VerifyStudentRequest request,
            UUID actorAdminId,
            UUID requesterUserId) {
        Objects.requireNonNull(request, "VerifyStudentRequest is required");
        Boolean approved = Objects.requireNonNull(request.approved(), "Approval decision is required");
        Student student = findStudentOrThrow(id);
        StudentVerificationStatus fromStatus = student.getVerificationStatus();
        Instant now = Instant.now();
        String action = approved ? "VERIFIED" : "REJECTED";

        if (actorAdminId != null) {
            Admin actorAdmin = findActiveAdmin(actorAdminId);
            if (approved) {
                student.verifyByAdmin(actorAdmin, now);
            } else {
                student.rejectByAdmin(actorAdmin, now);
            }
            Student saved = studentRepository.saveAndFlush(student);
            verificationLogRepository.save(new StudentVerificationLog(
                    saved,
                    action,
                    fromStatus,
                    saved.getVerificationStatus(),
                    actorAdmin,
                    actorAdmin.getDisplayName(),
                    ActorRole.ADMIN,
                    request.remarks()));
            verificationLogRepository.flush();
            if (approved) {
                attendanceRecordRepository.promotePendingRecordsToPresent(saved.getId());
            }
            return StudentResponse.from(saved);
        }

        if (requesterUserId != null
                && request.verifierUserId() != null
                && !requesterUserId.equals(request.verifierUserId())) {
            throw new AccessDeniedException("You cannot verify students on behalf of another user");
        }
        UUID effectiveVerifierId = requesterUserId != null ? requesterUserId : request.verifierUserId();
        Account actor = findActiveAccount(effectiveVerifierId, "Verifier");
        if (Objects.equals(student.getUser().getId(), actor.getId())) {
            throw new IllegalArgumentException("Students cannot verify or review their own enrollment");
        }

        ActorRole actorRole = resolveVerifierRole(actor);
        if (approved) {
            student.verify(actor, now);
        } else {
            student.reject(actor, now);
        }

        Student saved = studentRepository.saveAndFlush(student);
        recordLog(saved, action, fromStatus, saved.getVerificationStatus(), actor, actorRole, request.remarks());
        verificationLogRepository.flush();
        if (approved) {
            attendanceRecordRepository.promotePendingRecordsToPresent(saved.getId());
        }
        return StudentResponse.from(saved);
    }

    public List<StudentVerificationLogResponse> getVerificationLogs(Long studentId) {
        if (studentId == null || studentId <= 0) {
            throw new IllegalArgumentException("Student id must be a positive number");
        }
        if (!studentRepository.existsById(studentId)) {
            throw new ResourceNotFoundException("Student not found with id: " + studentId);
        }
        return verificationLogRepository.findByStudentIdOrderByCreatedAtDescIdDesc(studentId)
                .stream()
                .map(StudentVerificationLogResponse::from)
                .toList();
    }

    private ActorRole resolveVerifierRole(Account actor) {
        if (facultyRepository.existsByUserIdAndActiveTrueAndVerificationStatus(
                actor.getId(), FacultyVerificationStatus.VERIFIED)) {
            return ActorRole.FACULTY;
        }
        throw new AccessDeniedException(
                "Only a verified active faculty member or authorized admin can verify students");
    }

    private void recordLog(
            Student student,
            String action,
            StudentVerificationStatus fromStatus,
            StudentVerificationStatus toStatus,
            Account actor,
            ActorRole actorRole,
            String remarks) {
        StudentVerificationLog log = new StudentVerificationLog(
                student,
                action,
                fromStatus,
                toStatus,
                actor,
                resolveActorName(actor),
                actorRole,
                remarks);
        verificationLogRepository.save(log);
    }

    private static String resolveActorName(Account actor) {
        String[] candidates = {
                actor.getDisplayName(),
                actor.getUsername(),
                actor.getPrimaryEmail(),
                actor.getId().toString()
        };
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                String trimmed = candidate.strip();
                return trimmed.length() > 150 ? trimmed.substring(0, 150) : trimmed;
            }
        }
        return actor.getId().toString();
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
        Objects.requireNonNull(adminId, "Admin id is required");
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

    private Department findActiveDepartment(Long departmentId) {
        if (departmentId == null || departmentId <= 0) {
            throw new IllegalArgumentException("Department id must be a positive number");
        }
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
        if (!department.isActive()) {
            throw new IllegalArgumentException("Cannot assign student to an inactive department");
        }
        return department;
    }

    private Semester findActiveSemester(Long semesterId) {
        if (semesterId == null || semesterId <= 0) {
            throw new IllegalArgumentException("Semester id must be a positive number");
        }
        Semester semester = semesterRepository.findByIdWithAcademicYear(semesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Semester not found with id: " + semesterId));
        if (!semester.isActive()) {
            throw new IllegalArgumentException("Cannot assign student to an inactive semester");
        }
        return semester;
    }

    private Student findStudentOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Student id must be a positive number");
        }
        return studentRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + id));
    }
}
