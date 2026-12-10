package com.eacademics.server.dto.admin;

import com.eacademics.server.entity.admin.Admin;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Representation of a standalone Admin Console operator.
 */
public record AdminResponse(
        UUID id,
        String loginId,
        String displayName,
        boolean superAdmin,
        UUID assignedByAdminId,
        String assignedByName,
        String notes,
        boolean active,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt) {

    public static AdminResponse from(Admin admin) {
        Objects.requireNonNull(admin, "admin");
        Admin assignedBy = admin.getAssignedBy();

        return new AdminResponse(
                admin.getId(),
                admin.getLoginId(),
                admin.getDisplayName(),
                admin.isSuperAdmin(),
                assignedBy == null ? null : assignedBy.getId(),
                assignedBy == null ? null : assignedBy.getDisplayName(),
                admin.getNotes(),
                admin.isActive(),
                admin.getLastLoginAt(),
                admin.getCreatedAt(),
                admin.getUpdatedAt());
    }
}
