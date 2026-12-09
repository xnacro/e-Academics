package com.eacademics.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record JoinClassRequest(
        @NotNull(message = "Student user id is required")
        UUID studentUserId,

        @NotBlank(message = "Join code is required")
        @Size(min = 4, max = 20, message = "Join code must be between 4 and 20 characters")
        String joinCode) {
}
