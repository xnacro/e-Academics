package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import jakarta.validation.constraints.NotNull;

public record AccountStatusRequest(
        @NotNull(message = "Account status is required")
        Account.Status status) {
}
