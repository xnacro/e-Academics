package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.Student;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.StudentVerificationStatus;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record StudentResponse(
        Long id,
        UUID userId,
        String displayName,
        String username,
        String email,
        Long departmentId,
        String departmentCode,
        String departmentName,
        Long semesterId,
        short semesterNumber,
        String semesterName,
        String academicYearLabel,
        String rollNumber,
        String registrationNumber,
        String batchLabel,
        StudentVerificationStatus verificationStatus,
        UUID verifiedByUserId,
        UUID verifiedByAdminId,
        String verifiedByName,
        Instant verifiedAt,
        boolean cr,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static StudentResponse from(Student student) {
        Objects.requireNonNull(student, "student");
        Account user = student.getUser();
        Department department = student.getDepartment();
        Semester semester = student.getSemester();
        Account verifiedBy = student.getVerifiedBy();
        Admin verifiedByAdmin = student.getVerifiedByAdmin();
        String verifiedByName = verifiedByAdmin != null
                ? verifiedByAdmin.getDisplayName()
                : (verifiedBy == null ? null : verifiedBy.getDisplayName());

        return new StudentResponse(
                student.getId(),
                user.getId(),
                user.getDisplayName(),
                user.getUsername(),
                user.getPrimaryEmail(),
                department.getId(),
                department.getCode(),
                department.getName(),
                semester.getId(),
                semester.getSemesterNumber(),
                semester.getName(),
                semester.getAcademicYear().getLabel(),
                student.getRollNumber(),
                student.getRegistrationNumber(),
                student.getBatchLabel(),
                student.getVerificationStatus(),
                verifiedBy == null ? null : verifiedBy.getId(),
                verifiedByAdmin == null ? null : verifiedByAdmin.getId(),
                verifiedByName,
                student.getVerifiedAt(),
                student.isCr(),
                student.isActive(),
                student.getCreatedAt(),
                student.getUpdatedAt());
    }
}
