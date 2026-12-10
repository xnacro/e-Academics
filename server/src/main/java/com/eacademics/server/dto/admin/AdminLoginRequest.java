package com.eacademics.server.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Credential payload for Admin Console sign-in.
 */
public record AdminLoginRequest(
        @NotBlank(message = "Login ID is required")
        @Size(max = 150, message = "Login ID cannot exceed 150 characters")
        String loginId,

        @NotBlank(message = "Password is required")
        @Size(max = 128, message = "Password cannot exceed 128 characters")
        String password) {
}
