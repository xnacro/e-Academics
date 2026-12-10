package com.eacademics.server.services;

import com.eacademics.server.dto.CreateFacultyRequest;
import com.eacademics.server.dto.FacultyResponse;
import com.eacademics.server.dto.FacultySelfRequest;
import com.eacademics.server.dto.FacultyStatusRequest;
import com.eacademics.server.dto.UpdateFacultyRequest;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.DepartmentRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class FacultyService {

    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final AccountRepository accountRepository;
    private final DepartmentRepository departmentRepository;
    private final AdminRepository adminRepository;

    public FacultyService(
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            AccountRepository accountRepository,
            DepartmentRepository departmentRepository,
            AdminRepository adminRepository) {
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.accountRepository = accountRepository;
        this.departmentRepository = departmentRepository;
        this.adminRepository = adminRepository;
    }

    @Transactional
    public FacultyResponse create(CreateFacultyRequest request) {
        return create(request, null);
    }

    @Transactional
    public FacultyResponse create(CreateFacultyRequest request, UUID actorAdminId) {
        Objects.requireNonNull(request, "CreateFacultyRequest is required");
        Account user = accountRepository.findById(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found with id: " + request.userId()));
        if (user.getAccountStatus() != Account.Status.ACTIVE) {
            throw new IllegalArgumentException("Cannot assign faculty role to an inactive user account");
        }

        Department department = findActiveDepartment(request.departmentId());
        Faculty faculty;
        if (actorAdminId != null) {
            Admin assignedByAdmin = resolveAssignedByAdmin(actorAdminId);
            faculty = new Faculty(user, department, request.employeeCode(), request.designation(), assignedByAdmin);
        } else {
            Account assignedBy = resolveAssignedBy(request.assignedByUserId());
            faculty = new Faculty(user, department, request.employeeCode(), request.designation(), assignedBy);
        }

        if (studentRepository.existsByUserId(user.getId())) {
            throw new DuplicateResourceException("Account is already enrolled as a student and cannot be assigned faculty");
        }
        if (facultyRepository.existsByUserId(user.getId())) {
            throw new DuplicateResourceException("Faculty profile already exists for user: " + user.getId());
        }
        if (facultyRepository.existsByEmployeeCodeIgnoreCase(faculty.getEmployeeCode())) {
            throw new DuplicateResourceException("Employee code already exists: " + faculty.getEmployeeCode());
        }

        Faculty saved = facultyRepository.saveAndFlush(faculty);
        return FacultyResponse.from(saved);
    }

    @Transactional
    public FacultyResponse submitSelfRequest(UUID userId, FacultySelfRequest request) {
        Objects.requireNonNull(userId, "User id is required");
        Objects.requireNonNull(request, "FacultySelfRequest is required");
        Account user = accountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found with id: " + userId));
        if (user.getAccountStatus() != Account.Status.ACTIVE) {
            throw new IllegalArgumentException("Inactive account cannot submit a faculty access request");
        }
        if (studentRepository.existsByUserId(user.getId())) {
            throw new DuplicateResourceException("Account is already enrolled as a student");
        }
        if (facultyRepository.existsByUserId(user.getId())) {
            throw new DuplicateResourceException("Faculty request or profile already exists for this account");
        }

        Department department = findActiveDepartment(request.departmentId());
        Faculty pending = Faculty.selfRequest(user, department, request.employeeCode(), request.designation());
        if (facultyRepository.existsByEmployeeCodeIgnoreCase(pending.getEmployeeCode())) {
            throw new DuplicateResourceException("Employee code already exists: " + pending.getEmployeeCode());
        }

        Faculty saved = facultyRepository.saveAndFlush(pending);
        return FacultyResponse.from(saved);
    }

    @Transactional
    public FacultyResponse updateSelfRequest(UUID userId, FacultySelfRequest request) {
        Objects.requireNonNull(userId, "User id is required");
        Objects.requireNonNull(request, "FacultySelfRequest is required");
        Faculty faculty = facultyRepository.findByUserIdWithDetails(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty request not found for user: " + userId));

        String normalizedCode = Faculty.normalizeEmployeeCode(request.employeeCode());
        if (facultyRepository.existsByEmployeeCodeIgnoreCaseAndIdNot(normalizedCode, faculty.getId())) {
            throw new DuplicateResourceException("Employee code already exists: " + normalizedCode);
        }
        Department department = findActiveDepartment(request.departmentId());
        faculty.updatePendingRequest(department, normalizedCode, request.designation());
        Faculty saved = facultyRepository.saveAndFlush(faculty);
        return FacultyResponse.from(saved);
    }

    @Transactional
    public void cancelSelfRequest(UUID userId) {
        Objects.requireNonNull(userId, "User id is required");
        Faculty faculty = facultyRepository.findByUserIdWithDetails(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty request not found for user: " + userId));
        if (faculty.isVerifiedActive() || faculty.getVerificationStatus().name().equals("VERIFIED")) {
            throw new IllegalArgumentException("Verified faculty profiles cannot be cancelled here");
        }
        facultyRepository.delete(faculty);
    }

    public List<FacultyResponse> getAll(Long departmentId, boolean activeOnly) {
        List<Faculty> list;
        if (departmentId != null) {
            if (departmentId <= 0) {
                throw new IllegalArgumentException("Department id must be a positive number");
            }
            if (!departmentRepository.existsById(departmentId)) {
                throw new ResourceNotFoundException("Department not found with id: " + departmentId);
            }
            list = facultyRepository.findByDepartmentIdWithDetails(departmentId, activeOnly);
        } else {
            list = facultyRepository.findAllWithDetails(activeOnly);
        }
        return list.stream()
                .map(FacultyResponse::from)
                .toList();
    }

    public FacultyResponse getById(Long id) {
        return FacultyResponse.from(findFacultyOrThrow(id));
    }

    public FacultyResponse getByUserId(UUID userId) {
        Objects.requireNonNull(userId, "User id is required");
        Faculty faculty = facultyRepository.findByUserIdWithDetails(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty profile not found for user: " + userId));
        return FacultyResponse.from(faculty);
    }

    @Transactional
    public FacultyResponse update(Long id, UpdateFacultyRequest request) {
        Objects.requireNonNull(request, "UpdateFacultyRequest is required");
        Faculty faculty = findFacultyOrThrow(id);
        Department department = findActiveDepartment(request.departmentId());

        faculty.updateDetails(department, request.designation());
        Faculty saved = facultyRepository.saveAndFlush(faculty);
        return FacultyResponse.from(saved);
    }

    @Transactional
    public FacultyResponse updateStatus(Long id, FacultyStatusRequest request) {
        Objects.requireNonNull(request, "FacultyStatusRequest is required");
        Boolean active = Objects.requireNonNull(request.active(), "Active status is required");
        Faculty faculty = findFacultyOrThrow(id);

        faculty.setActive(active);
        Faculty saved = facultyRepository.saveAndFlush(faculty);
        return FacultyResponse.from(saved);
    }

    private Department findActiveDepartment(Long departmentId) {
        if (departmentId == null || departmentId <= 0) {
            throw new IllegalArgumentException("Department id must be a positive number");
        }
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
        if (!department.isActive()) {
            throw new IllegalArgumentException("Cannot assign faculty to an inactive department");
        }
        return department;
    }

    private Account resolveAssignedBy(UUID assignedByUserId) {
        if (assignedByUserId == null) {
            return null;
        }
        Account admin = accountRepository.findById(assignedByUserId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Assigning admin account not found with id: " + assignedByUserId));
        if (admin.getAccountStatus() != Account.Status.ACTIVE) {
            throw new IllegalArgumentException("Assigning admin account is not active");
        }
        return admin;
    }

    private Admin resolveAssignedByAdmin(UUID actorAdminId) {
        Admin admin = adminRepository.findById(actorAdminId)
                .orElseThrow(() -> new ResourceNotFoundException("Assigning admin not found with id: " + actorAdminId));
        if (!admin.isActive()) {
            throw new IllegalArgumentException("Assigning admin account is not active");
        }
        return admin;
    }

    private Faculty findFacultyOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Faculty id must be a positive number");
        }
        return facultyRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty not found with id: " + id));
    }
}
