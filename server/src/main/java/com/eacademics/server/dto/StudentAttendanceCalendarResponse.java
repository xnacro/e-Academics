package com.eacademics.server.dto;

import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.enums.SessionType;
import com.eacademics.server.enums.SubjectType;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record StudentAttendanceCalendarResponse(
        UUID studentUserId,
        Long facultyClassId,
        LocalDate fromDate,
        LocalDate toDate,
        int totalClasses,
        int attendedCount,
        int pendingVerificationCount,
        int absentCount,
        double attendancePercentage,
        List<SubjectFilterOption> subjects,
        List<DayEntry> days) {

    public record SubjectFilterOption(
            Long facultyClassId,
            String subjectName,
            String subjectCode,
            SubjectType subjectType) {
    }

    public record SessionItem(
            Long sessionId,
            Long facultyClassId,
            String subjectName,
            String subjectCode,
            SubjectType subjectType,
            LocalDate sessionDate,
            LocalTime scheduledStart,
            LocalTime scheduledEnd,
            SessionType sessionType,
            String roomLabel,
            String topicCovered,
            AttendanceSessionStatus sessionStatus,
            String state,
            boolean marked,
            Instant markedAt) {
    }

    public record DayEntry(
            LocalDate date,
            String dayState,
            int totalClasses,
            int presentCount,
            int pendingCount,
            int absentCount,
            int liveCount,
            List<SessionItem> sessions) {
    }
}
