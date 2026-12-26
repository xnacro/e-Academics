package com.eacademics.server.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload used by an authenticated Admin operator to update their own password.
 */
public record ChangeAdminPasswordRequest(
        @NotBlank(message = "Current password is required")
        @Size(max = 128, message = "Current password cannot exceed 128 characters")
        String currentPassword,

        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 128, message = "New password must be between 8 and 128 characters")
        String newPassword) {
}
