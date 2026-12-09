package com.eacademics.server.dto;

import com.eacademics.server.entity.Department;
import java.time.Instant;
import java.util.Objects;

public record DepartmentResponse(
        Long id,
        String code,
        String name,
        String description,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static DepartmentResponse from(Department department) {
        Objects.requireNonNull(department, "department");
        return new DepartmentResponse(
                department.getId(),
                department.getCode(),
                department.getName(),
                department.getDescription(),
                department.isActive(),
                department.getCreatedAt(),
                department.getUpdatedAt());
    }
}
