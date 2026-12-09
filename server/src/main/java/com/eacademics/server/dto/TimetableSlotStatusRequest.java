package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;

public record TimetableSlotStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active) {
}
