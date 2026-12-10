package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.StudentVerificationLog;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.ActorRole;
import com.eacademics.server.enums.StudentVerificationStatus;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record StudentVerificationLogResponse(
        Long id,
        Long studentId,
        String action,
        StudentVerificationStatus fromStatus,
        StudentVerificationStatus toStatus,
        UUID actedByUserId,
        UUID actedByAdminId,
        String actorName,
        ActorRole actorRole,
        String remarks,
        Instant createdAt) {

    public static StudentVerificationLogResponse from(StudentVerificationLog log) {
        Objects.requireNonNull(log, "log");
        Account actedBy = log.getActedBy();
        Admin actedByAdmin = log.getActedByAdmin();
        return new StudentVerificationLogResponse(
                log.getId(),
                log.getStudent().getId(),
                log.getAction(),
                log.getFromStatus(),
                log.getToStatus(),
                actedBy == null ? null : actedBy.getId(),
                actedByAdmin == null ? null : actedByAdmin.getId(),
                log.getActorName(),
                log.getActorRole(),
                log.getRemarks(),
                log.getCreatedAt());
    }
}
