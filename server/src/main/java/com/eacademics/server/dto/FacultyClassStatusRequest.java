package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;

public record FacultyClassStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active) {
}
