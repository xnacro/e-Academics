package com.eacademics.server.services;

import com.eacademics.server.dto.ClassEnrollmentResponse;
import com.eacademics.server.dto.CreateFacultyClassRequest;
import com.eacademics.server.dto.FacultyClassResponse;
import com.eacademics.server.dto.FacultyClassStatusRequest;
import com.eacademics.server.dto.JoinClassRequest;
import com.eacademics.server.dto.UpdateFacultyClassRequest;
import com.eacademics.server.entity.ClassEnrollment;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.Student;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.ClassEnrollmentRepository;
import com.eacademics.server.repository.DepartmentRepository;
import com.eacademics.server.repository.FacultyClassRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.SemesterRepository;
import com.eacademics.server.repository.StudentRepository;
import java.security.SecureRandom;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class FacultyClassService {

    private static final String JOIN_CODE_PREFIX = "CL-";
    private static final String JOIN_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int JOIN_CODE_RANDOM_LENGTH = 6;
    private static final int MAX_JOIN_CODE_GENERATION_ATTEMPTS = 25;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final FacultyClassRepository facultyClassRepository;
    private final ClassEnrollmentRepository classEnrollmentRepository;
    private final FacultyRepository facultyRepository;
    private final SemesterRepository semesterRepository;
    private final DepartmentRepository departmentRepository;
    private final StudentRepository studentRepository;

    public FacultyClassService(
            FacultyClassRepository facultyClassRepository,
            ClassEnrollmentRepository classEnrollmentRepository,
            FacultyRepository facultyRepository,
            SemesterRepository semesterRepository,
            DepartmentRepository departmentRepository,
            StudentRepository studentRepository) {
        this.facultyClassRepository = facultyClassRepository;
        this.classEnrollmentRepository = classEnrollmentRepository;
        this.facultyRepository = facultyRepository;
        this.semesterRepository = semesterRepository;
        this.departmentRepository = departmentRepository;
        this.studentRepository = studentRepository;
    }

    @Transactional
    public FacultyClassResponse createClass(CreateFacultyClassRequest request) {
        return createClass(request, null);
    }

    @Transactional
    public FacultyClassResponse createClass(CreateFacultyClassRequest request, UUID requesterUserId) {
        Objects.requireNonNull(request, "CreateFacultyClassRequest is required");
        Faculty faculty = findActiveFaculty(request.facultyId());
        if (requesterUserId != null && !faculty.getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only create classes for your own faculty profile");
        }
        Semester semester = findActiveSemester(request.semesterId());
        Set<Department> allowedDepartments = resolveActiveDepartments(request.departmentIds());

        String joinCode = resolveJoinCode(request.joinCode());
        boolean openToDepartments = request.openToDepartments() == null || request.openToDepartments();

        FacultyClass facultyClass = new FacultyClass(
                faculty,
                semester,
                allowedDepartments,
                request.batchLabel(),
                request.subjectName(),
                request.subjectCode(),
                request.subjectType(),
                joinCode,
                openToDepartments);

        FacultyClass saved = facultyClassRepository.saveAndFlush(facultyClass);
        return FacultyClassResponse.from(saved);
    }

    public List<FacultyClassResponse> getAll(Long facultyId, boolean activeOnly) {
        return getAll(facultyId, activeOnly, null);
    }

    public List<FacultyClassResponse> getAll(Long facultyId, boolean activeOnly, UUID requesterUserId) {
        Long scopedFacultyId = facultyId;
        if (requesterUserId != null) {
            Faculty caller = findVerifiedCallerFaculty(requesterUserId);
            if (facultyId != null) {
                if (facultyId <= 0) {
                    throw new IllegalArgumentException("Faculty id must be a positive number");
                }
                if (!caller.getId().equals(facultyId)) {
                    throw new AccessDeniedException("You can only view classes belonging to your own faculty profile");
                }
            }
            scopedFacultyId = caller.getId();
        }
        List<FacultyClass> classes;
        if (scopedFacultyId != null) {
            if (scopedFacultyId <= 0) {
                throw new IllegalArgumentException("Faculty id must be a positive number");
            }
            if (!facultyRepository.existsById(scopedFacultyId)) {
                throw new ResourceNotFoundException("Faculty not found with id: " + scopedFacultyId);
            }
            classes = facultyClassRepository.findByFacultyIdWithDetails(scopedFacultyId).stream()
                    .filter(fc -> !activeOnly || fc.isActive())
                    .toList();
        } else {
            classes = activeOnly
                    ? facultyClassRepository.findActiveWithDetails()
                    : facultyClassRepository.findAllWithDetails();
        }
        return classes.stream().map(FacultyClassResponse::from).toList();
    }

    public FacultyClassResponse getById(Long id) {
        return getById(id, null);
    }

    public FacultyClassResponse getById(Long id, UUID requesterUserId) {
        FacultyClass facultyClass = findFacultyClassOrThrow(id);
        verifyClassOwnerIfCampus(facultyClass, requesterUserId, "view this class");
        return FacultyClassResponse.from(facultyClass);
    }

    @Transactional
    public FacultyClassResponse updateClass(Long id, UpdateFacultyClassRequest request) {
        return updateClass(id, request, null);
    }

    @Transactional
    public FacultyClassResponse updateClass(Long id, UpdateFacultyClassRequest request, UUID requesterUserId) {
        Objects.requireNonNull(request, "UpdateFacultyClassRequest is required");
        FacultyClass facultyClass = findFacultyClassOrThrow(id);
        verifyClassOwnerIfCampus(facultyClass, requesterUserId, "update this class");
        Semester semester = findActiveSemester(request.semesterId());
        Set<Department> allowedDepartments = resolveActiveDepartments(request.departmentIds());

        facultyClass.setSemester(semester);
        facultyClass.replaceAllowedDepartments(allowedDepartments);
        facultyClass.setBatchLabel(request.batchLabel());
        facultyClass.setSubjectName(request.subjectName());
        facultyClass.setSubjectCode(request.subjectCode());
        facultyClass.setSubjectType(request.subjectType());
        facultyClass.setOpenToDepartments(request.openToDepartments());

        FacultyClass saved = facultyClassRepository.saveAndFlush(facultyClass);
        return FacultyClassResponse.from(saved);
    }

    @Transactional
    public FacultyClassResponse updateStatus(Long id, FacultyClassStatusRequest request) {
        return updateStatus(id, request, null);
    }

    @Transactional
    public FacultyClassResponse updateStatus(Long id, FacultyClassStatusRequest request, UUID requesterUserId) {
        Objects.requireNonNull(request, "FacultyClassStatusRequest is required");
        FacultyClass facultyClass = findFacultyClassOrThrow(id);
        verifyClassOwnerIfCampus(facultyClass, requesterUserId, "change status for this class");
        facultyClass.setActive(request.active());
        FacultyClass saved = facultyClassRepository.saveAndFlush(facultyClass);
        return FacultyClassResponse.from(saved);
    }

    public List<FacultyClassResponse> getVisibleClassesForStudent(UUID studentUserId) {
        Student student = findActiveStudentByUserId(studentUserId);
        List<FacultyClass> visibleClasses = facultyClassRepository.findVisibleForStudent(
                student.getId(),
                student.getDepartment().getId(),
                student.getSemester().getId(),
                student.getBatchLabel());
        return visibleClasses.stream().map(FacultyClassResponse::from).toList();
    }

    @Transactional
    public ClassEnrollmentResponse joinByCode(JoinClassRequest request) {
        Objects.requireNonNull(request, "JoinClassRequest is required");
        Student student = findActiveStudentByUserId(request.studentUserId());
        String normalizedCode = FacultyClass.normalizeJoinCode(request.joinCode());

        FacultyClass facultyClass = facultyClassRepository.findByJoinCodeWithDetails(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("No class found for join code: " + normalizedCode));

        if (!facultyClass.isActive()) {
            throw new IllegalArgumentException("This class is inactive and no longer accepting enrollments");
        }

        validateStudentEligibility(facultyClass, student);

        ClassEnrollment enrollment = classEnrollmentRepository
                .findByFacultyClassIdAndStudentId(facultyClass.getId(), student.getId())
                .map(existing -> {
                    if (existing.isActive()) {
                        throw new DuplicateResourceException("Student has already joined this class");
                    }
                    existing.setActive(true);
                    return existing;
                })
                .orElseGet(() -> new ClassEnrollment(facultyClass, student));

        ClassEnrollment saved = classEnrollmentRepository.saveAndFlush(enrollment);
        ClassEnrollment reloaded = classEnrollmentRepository.findByIdWithDetails(saved.getId())
                .orElse(saved);
        return ClassEnrollmentResponse.from(reloaded);
    }

    public List<ClassEnrollmentResponse> getEnrolledStudents(Long facultyClassId) {
        return getEnrolledStudents(facultyClassId, null);
    }

    public List<ClassEnrollmentResponse> getEnrolledStudents(Long facultyClassId, UUID requesterUserId) {
        FacultyClass facultyClass = findFacultyClassOrThrow(facultyClassId);
        verifyClassOwnerIfCampus(facultyClass, requesterUserId, "view enrolled students for this class");
        return classEnrollmentRepository.findByFacultyClassIdWithDetails(facultyClassId).stream()
                .map(ClassEnrollmentResponse::from)
                .toList();
    }

    private Faculty findVerifiedCallerFaculty(UUID requesterUserId) {
        return facultyRepository.findByUserIdWithDetails(requesterUserId)
                .filter(Faculty::isVerifiedActive)
                .orElseThrow(() -> new AccessDeniedException("Verified faculty access is required"));
    }

    private static void verifyClassOwnerIfCampus(
            FacultyClass facultyClass,
            UUID requesterUserId,
            String actionDescription) {
        if (requesterUserId != null && !facultyClass.getFaculty().getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only " + actionDescription + " if you own the class");
        }
    }

    private void validateStudentEligibility(FacultyClass facultyClass, Student student) {
        Long studentDeptId = student.getDepartment().getId();
        boolean departmentAllowed = facultyClass.getAllowedDepartments().stream()
                .anyMatch(dept -> dept.getId().equals(studentDeptId));
        if (!departmentAllowed) {
            throw new IllegalArgumentException(
                    "Your department (" + student.getDepartment().getCode() + ") is not allowed in this class");
        }

        if (!facultyClass.getSemester().getId().equals(student.getSemester().getId())) {
            throw new IllegalArgumentException(
                    "Your semester (" + student.getSemester().getName()
                            + ") does not match this class semester ("
                            + facultyClass.getSemester().getName() + ")");
        }

        String classBatch = facultyClass.getBatchLabel();
        if (classBatch != null && !classBatch.equals(student.getBatchLabel())) {
            throw new IllegalArgumentException(
                    "Your batch (" + student.getBatchLabel() + ") does not match this class batch (" + classBatch + ")");
        }
    }

    private String resolveJoinCode(String rawJoinCode) {
        if (rawJoinCode != null && !rawJoinCode.isBlank()) {
            String normalized = FacultyClass.normalizeJoinCode(rawJoinCode);
            if (facultyClassRepository.existsByJoinCodeIgnoreCase(normalized)) {
                throw new DuplicateResourceException("Join code already exists: " + normalized);
            }
            return normalized;
        }

        for (int attempt = 0; attempt < MAX_JOIN_CODE_GENERATION_ATTEMPTS; attempt++) {
            String candidate = generateRandomJoinCode();
            if (!facultyClassRepository.existsByJoinCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique class join code; please retry");
    }

    private String generateRandomJoinCode() {
        StringBuilder code = new StringBuilder(JOIN_CODE_PREFIX.length() + JOIN_CODE_RANDOM_LENGTH);
        code.append(JOIN_CODE_PREFIX);
        for (int i = 0; i < JOIN_CODE_RANDOM_LENGTH; i++) {
            int idx = SECURE_RANDOM.nextInt(JOIN_CODE_ALPHABET.length());
            code.append(JOIN_CODE_ALPHABET.charAt(idx));
        }
        return code.toString();
    }

    private Faculty findActiveFaculty(Long facultyId) {
        if (facultyId == null || facultyId <= 0) {
            throw new IllegalArgumentException("Faculty id must be a positive number");
        }
        Faculty faculty = facultyRepository.findByIdWithDetails(facultyId)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty not found with id: " + facultyId));
        if (!faculty.isVerifiedActive()) {
            throw new IllegalArgumentException("Faculty account must be verified and active before creating classes");
        }
        return faculty;
    }

    private Semester findActiveSemester(Long semesterId) {
        if (semesterId == null || semesterId <= 0) {
            throw new IllegalArgumentException("Semester id must be a positive number");
        }
        Semester semester = semesterRepository.findByIdWithAcademicYear(semesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Semester not found with id: " + semesterId));
        if (!semester.isActive()) {
            throw new IllegalArgumentException("Cannot assign class to an inactive semester");
        }
        return semester;
    }

    private Set<Department> resolveActiveDepartments(Set<Long> departmentIds) {
        if (departmentIds == null || departmentIds.isEmpty()) {
            throw new IllegalArgumentException("At least one department id is required");
        }
        for (Long deptId : departmentIds) {
            if (deptId == null || deptId <= 0) {
                throw new IllegalArgumentException("Department id must be a positive number");
            }
        }

        Map<Long, Department> foundById = departmentRepository.findAllById(departmentIds).stream()
                .collect(Collectors.toMap(Department::getId, Function.identity()));

        Set<Department> resolved = new LinkedHashSet<>();
        for (Long deptId : departmentIds) {
            Department department = foundById.get(deptId);
            if (department == null) {
                throw new ResourceNotFoundException("Department not found with id: " + deptId);
            }
            if (!department.isActive()) {
                throw new IllegalArgumentException(
                        "Cannot target inactive department: " + department.getCode());
            }
            resolved.add(department);
        }
        return resolved;
    }

    private FacultyClass findFacultyClassOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Faculty class id must be a positive number");
        }
        return facultyClassRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Faculty class not found with id: " + id));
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
}
