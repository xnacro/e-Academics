package com.eacademics.server.dto;

import jakarta.validation.constraints.Min;
import java.util.UUID;

public record CloseAttendanceSessionRequest(
        @Min(value = 0, message = "Physical headcount cannot be negative")
        Integer physicalHeadcount,

        Boolean markEnrolledAbsent,

        UUID closedByUserId) {
}
