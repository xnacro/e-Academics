package com.eacademics.server.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateSemesterRequest(
        @NotNull(message = "Academic year id is required")
        @Positive(message = "Academic year id must be a positive number")
        Long academicYearId,

        @NotNull(message = "Semester number is required")
        @Min(value = 1, message = "Semester number must be between 1 and 12")
        @Max(value = 12, message = "Semester number must be between 1 and 12")
        Short semesterNumber,

        @NotBlank(message = "Semester name is required")
        @Size(max = 100, message = "Semester name cannot exceed 100 characters")
        String name,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate) {
}
