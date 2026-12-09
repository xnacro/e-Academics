package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;

public record AcademicYearStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active) {
}
