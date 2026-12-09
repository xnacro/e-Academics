package com.eacademics.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateFacultyRequest(
        @NotNull(message = "User id is required")
        UUID userId,

        @NotNull(message = "Department id is required")
        @Positive(message = "Department id must be a positive number")
        Long departmentId,

        @NotBlank(message = "Employee code is required")
        @Size(min = 2, max = 30, message = "Employee code must be between 2 and 30 characters")
        String employeeCode,

        @NotBlank(message = "Designation is required")
        @Size(max = 100, message = "Designation cannot exceed 100 characters")
        String designation,

        UUID assignedByUserId) {
}
