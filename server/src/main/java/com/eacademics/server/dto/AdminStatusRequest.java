package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;

public record AdminStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active) {
}
