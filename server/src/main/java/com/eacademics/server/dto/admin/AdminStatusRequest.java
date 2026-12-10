package com.eacademics.server.dto.admin;

import jakarta.validation.constraints.NotNull;

/**
 * Request to activate or revoke a standard Admin Console operator.
 */
public record AdminStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active) {
}
