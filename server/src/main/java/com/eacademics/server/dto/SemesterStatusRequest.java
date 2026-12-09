package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;

public record SemesterStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active) {
}
