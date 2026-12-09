package com.eacademics.server.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record RecordHeadcountRequest(
        @NotNull(message = "Actor user id is required")
        UUID actorUserId,

        @NotNull(message = "Physical headcount is required")
        @Min(value = 0, message = "Physical headcount cannot be negative")
        Integer physicalHeadcount) {
}
