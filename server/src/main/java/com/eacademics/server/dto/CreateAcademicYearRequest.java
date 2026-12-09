package com.eacademics.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateAcademicYearRequest(
        @NotBlank(message = "Academic year label is required")
        @Size(max = 20, message = "Academic year label cannot exceed 20 characters")
        String label,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate,

        Boolean current) {
}
