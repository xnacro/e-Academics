package com.eacademics.server.dto.admin;

import jakarta.validation.constraints.NotNull;

/**
 * Request to grant or revoke Class Representative flag on a verified student.
 */
public record ToggleCrRequest(
        @NotNull(message = "CR status flag is required")
        Boolean cr) {
}
