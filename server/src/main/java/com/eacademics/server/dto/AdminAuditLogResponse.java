package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.AdminAuditLog;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record AdminAuditLogResponse(
        Long id,
        UUID actorUserId,
        String actorName,
        String actorEmail,
        String action,
        String targetType,
        String targetId,
        String summary,
        Instant createdAt) {

    public static AdminAuditLogResponse from(AdminAuditLog log) {
        Objects.requireNonNull(log, "log");
        Account actor = log.getActor();
        String actorName = actor.getDisplayName() != null && !actor.getDisplayName().isBlank()
                ? actor.getDisplayName()
                : actor.getPrimaryEmail();

        return new AdminAuditLogResponse(
                log.getId(),
                actor.getId(),
                actorName,
                actor.getPrimaryEmail(),
                log.getAction(),
                log.getTargetType(),
                log.getTargetId(),
                log.getSummary(),
                log.getCreatedAt());
    }
}
