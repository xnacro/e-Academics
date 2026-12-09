package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record VerifyStudentRequest(
        @NotNull(message = "Verifier user id is required")
        UUID verifierUserId,

        @NotNull(message = "Approval decision is required")
        Boolean approved,

        @Size(max = 300, message = "Remarks cannot exceed 300 characters")
        String remarks,

        Boolean adminOverride) {
}
