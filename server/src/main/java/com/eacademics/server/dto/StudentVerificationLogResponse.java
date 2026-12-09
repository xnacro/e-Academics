package com.eacademics.server.dto;

import com.eacademics.server.entity.StudentVerificationLog;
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
        String actorName,
        ActorRole actorRole,
        String remarks,
        Instant createdAt) {

    public static StudentVerificationLogResponse from(StudentVerificationLog log) {
        Objects.requireNonNull(log, "log");
        return new StudentVerificationLogResponse(
                log.getId(),
                log.getStudent().getId(),
                log.getAction(),
                log.getFromStatus(),
                log.getToStatus(),
                log.getActedBy().getId(),
                log.getActorName(),
                log.getActorRole(),
                log.getRemarks(),
                log.getCreatedAt());
    }
}
