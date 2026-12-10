package com.eacademics.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateStudentRequest(
        @NotNull(message = "User id is required")
        UUID userId,

        @NotNull(message = "Department id is required")
        @Positive(message = "Department id must be a positive number")
        Long departmentId,

        @NotNull(message = "Semester id is required")
        @Positive(message = "Semester id must be a positive number")
        Long semesterId,

        @NotBlank(message = "Roll number is required")
        @Size(min = 2, max = 30, message = "Roll number must be between 2 and 30 characters")
        String rollNumber,

        @Size(max = 40, message = "Registration number cannot exceed 40 characters")
        String registrationNumber,

        @NotBlank(message = "Batch label is required")
        @Size(max = 20, message = "Batch label cannot exceed 20 characters")
        String batchLabel) {
}
