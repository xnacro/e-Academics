package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.FacultyVerificationStatus;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record FacultyResponse(
        Long id,
        UUID userId,
        String displayName,
        String username,
        String email,
        Long departmentId,
        String departmentCode,
        String departmentName,
        String employeeCode,
        String designation,
        UUID assignedByUserId,
        UUID assignedByAdminId,
        String assignedByName,
        FacultyVerificationStatus verificationStatus,
        UUID verifiedByAdminId,
        String verifiedByName,
        Instant verifiedAt,
        String verificationRemarks,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static FacultyResponse from(Faculty faculty) {
        Objects.requireNonNull(faculty, "faculty");
        Account user = faculty.getUser();
        Department department = faculty.getDepartment();
        Account assignedBy = faculty.getAssignedBy();
        Admin assignedByAdmin = faculty.getAssignedByAdmin();
        Admin verifiedByAdmin = faculty.getVerifiedByAdmin();
        String assignedByName = assignedByAdmin != null
                ? assignedByAdmin.getDisplayName()
                : (assignedBy == null ? null : assignedBy.getDisplayName());

        return new FacultyResponse(
                faculty.getId(),
                user.getId(),
                user.getDisplayName(),
                user.getUsername(),
                user.getPrimaryEmail(),
                department.getId(),
                department.getCode(),
                department.getName(),
                faculty.getEmployeeCode(),
                faculty.getDesignation(),
                assignedBy == null ? null : assignedBy.getId(),
                assignedByAdmin == null ? null : assignedByAdmin.getId(),
                assignedByName,
                faculty.getVerificationStatus(),
                verifiedByAdmin == null ? null : verifiedByAdmin.getId(),
                verifiedByAdmin == null ? null : verifiedByAdmin.getDisplayName(),
                faculty.getVerifiedAt(),
                faculty.getVerificationRemarks(),
                faculty.isActive(),
                faculty.getCreatedAt(),
                faculty.getUpdatedAt());
    }
}
