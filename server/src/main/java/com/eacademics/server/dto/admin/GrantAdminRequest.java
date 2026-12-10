package com.eacademics.server.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload used by Super Admin to provision a new standard Admin Console operator.
 */
public record GrantAdminRequest(
        @NotBlank(message = "Login ID is required")
        @Size(min = 3, max = 150, message = "Login ID must be between 3 and 150 characters")
        String loginId,

        @NotBlank(message = "Display name is required")
        @Size(min = 2, max = 120, message = "Display name must be between 2 and 120 characters")
        String displayName,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters")
        String password,

        @Size(max = 250, message = "Notes cannot exceed 250 characters")
        String notes) {
}
