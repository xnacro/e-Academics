package com.eacademics.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateDepartmentRequest(
        @NotBlank(message = "Department code is required")
        @Size(min = 2, max = 30, message = "Department code must be between 2 and 30 characters")
        String code,

        @NotBlank(message = "Department name is required")
        @Size(max = 150, message = "Department name cannot exceed 150 characters")
        String name,

        @Size(max = 500, message = "Department description cannot exceed 500 characters")
        String description) {
}
