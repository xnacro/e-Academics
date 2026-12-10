package com.eacademics.server.dto.admin;

import com.eacademics.server.entity.admin.Admin;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Authenticated operator identity summary for the standalone Admin Console.
 */
public record AdminCallerResponse(
        UUID adminId,
        String loginId,
        String displayName,
        boolean superAdmin,
        List<String> roles,
        Instant lastLoginAt) {

    public static AdminCallerResponse from(Admin admin) {
        Objects.requireNonNull(admin, "admin");
        List<String> roles = admin.isSuperAdmin()
                ? List.of("SUPER_ADMIN", "ADMIN")
                : List.of("ADMIN");
        return new AdminCallerResponse(
                admin.getId(),
                admin.getLoginId(),
                admin.getDisplayName(),
                admin.isSuperAdmin(),
                roles,
                admin.getLastLoginAt());
    }
}
