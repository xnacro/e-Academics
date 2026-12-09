package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;

public record DepartmentStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active) {
}
