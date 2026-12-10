package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;

public record ToggleCrRequest(
        @NotNull(message = "CR status flag is required")
        Boolean cr) {
}
