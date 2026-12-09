package com.eacademics.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateDepartmentRequest(
        @NotBlank(message = "Department name is required")
        @Size(max = 150, message = "Department name cannot exceed 150 characters")
        String name,

        @Size(max = 500, message = "Department description cannot exceed 500 characters")
        String description) {
}
