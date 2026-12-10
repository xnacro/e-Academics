package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Admin;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record AdminResponse(
        Long id,
        UUID userId,
        String email,
        String username,
        String displayName,
        boolean superAdmin,
        UUID assignedByUserId,
        String assignedByName,
        String notes,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static AdminResponse from(Admin admin) {
        Objects.requireNonNull(admin, "admin");
        Account user = admin.getUser();
        Account assignedBy = admin.getAssignedBy();

        return new AdminResponse(
                admin.getId(),
                user.getId(),
                user.getPrimaryEmail(),
                user.getUsername(),
                user.getDisplayName(),
                admin.isSuperAdmin(),
                assignedBy == null ? null : assignedBy.getId(),
                assignedBy == null ? null : assignedBy.getDisplayName(),
                admin.getNotes(),
                admin.isActive(),
                admin.getCreatedAt(),
                admin.getUpdatedAt());
    }
}
