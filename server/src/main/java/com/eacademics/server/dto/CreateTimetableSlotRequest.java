package com.eacademics.server.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record CreateTimetableSlotRequest(
        @NotNull(message = "Faculty class id is required")
        Long facultyClassId,

        @NotNull(message = "Day of week is required")
        DayOfWeek dayOfWeek,

        @NotNull(message = "Start time is required")
        LocalTime startTime,

        @NotNull(message = "End time is required")
        LocalTime endTime,

        @Size(max = 50, message = "Room label cannot exceed 50 characters")
        String roomLabel) {
}
