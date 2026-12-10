package com.eacademics.server.dto.admin;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VerifyFacultyRequest(
        @NotNull(message = "Approval decision is required")
        Boolean approved,

        @Size(max = 300, message = "Remarks cannot exceed 300 characters")
        String remarks) {
}
