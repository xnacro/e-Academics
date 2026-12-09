package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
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
        String assignedByName,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static FacultyResponse from(Faculty faculty) {
        Objects.requireNonNull(faculty, "faculty");
        Account user = faculty.getUser();
        Department department = faculty.getDepartment();
        Account assignedBy = faculty.getAssignedBy();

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
                assignedBy == null ? null : assignedBy.getDisplayName(),
                faculty.isActive(),
                faculty.getCreatedAt(),
                faculty.getUpdatedAt());
    }
}
