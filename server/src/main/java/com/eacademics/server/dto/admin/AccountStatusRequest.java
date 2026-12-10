package com.eacademics.server.dto.admin;

import com.eacademics.server.entity.Account;
import jakarta.validation.constraints.NotNull;

/**
 * Request to activate, suspend, or deactivate a Campus user account.
 */
public record AccountStatusRequest(
        @NotNull(message = "Account status is required")
        Account.Status status) {
}
