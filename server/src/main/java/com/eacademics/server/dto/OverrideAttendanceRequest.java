package com.eacademics.server.dto;

import com.eacademics.server.enums.AttendanceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record OverrideAttendanceRequest(
        @NotNull(message = "Actor user id is required")
        UUID actorUserId,

        @NotNull(message = "Student id is required")
        Long studentId,

        @NotNull(message = "Attendance status is required")
        AttendanceStatus status,

        @NotBlank(message = "Override reason is required")
        @Size(max = 250, message = "Override reason cannot exceed 250 characters")
        String reason,

        Boolean adminOverride) {
}
