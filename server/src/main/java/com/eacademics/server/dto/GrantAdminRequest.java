package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record GrantAdminRequest(
        @NotNull(message = "User id is required")
        UUID userId,

        Boolean superAdmin,

        @Size(max = 250, message = "Notes cannot exceed 250 characters")
        String notes) {
}
