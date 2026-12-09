package com.eacademics.server.dto;

import com.eacademics.server.enums.SessionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

public record StartAttendanceSessionRequest(
        @NotNull(message = "Faculty class id is required")
        Long facultyClassId,

        LocalDate sessionDate,

        @NotNull(message = "Scheduled start time is required")
        LocalTime scheduledStart,

        @NotNull(message = "Scheduled end time is required")
        LocalTime scheduledEnd,

        @NotNull(message = "Session type is required")
        SessionType sessionType,

        Boolean addToRoutine,

        @Size(max = 50, message = "Room label cannot exceed 50 characters")
        String roomLabel,

        @Size(max = 250, message = "Topic covered cannot exceed 250 characters")
        String topicCovered,

        @Min(value = 0, message = "Physical headcount cannot be negative")
        Integer physicalHeadcount,

        @Min(value = 5, message = "OTP validity must be between 5 and 10 minutes")
        @Max(value = 10, message = "OTP validity must be between 5 and 10 minutes")
        Integer otpValidityMinutes,

        Double geofenceLat,

        Double geofenceLng,

        @Min(value = 1, message = "Geofence radius must be greater than 0 meters")
        Integer geofenceRadiusMeters) {
}
