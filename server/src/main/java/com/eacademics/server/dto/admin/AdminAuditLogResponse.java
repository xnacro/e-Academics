package com.eacademics.server.dto.admin;

import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.entity.admin.AdminAuditLog;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Read model for administrative audit events.
 */
public record AdminAuditLogResponse(
        Long id,
        UUID actorAdminId,
        String actorName,
        String actorLoginId,
        String action,
        String targetType,
        String targetId,
        String summary,
        Instant createdAt) {

    public static AdminAuditLogResponse from(AdminAuditLog log) {
        Objects.requireNonNull(log, "log");
        Admin actor = log.getActor();
        String actorName = actor.getDisplayName() != null && !actor.getDisplayName().isBlank()
                ? actor.getDisplayName()
                : actor.getLoginId();

        return new AdminAuditLogResponse(
                log.getId(),
                actor.getId(),
                actorName,
                actor.getLoginId(),
                log.getAction(),
                log.getTargetType(),
                log.getTargetId(),
                log.getSummary(),
                log.getCreatedAt());
    }
}
