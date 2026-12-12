package com.eacademics.server.dto;

import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.enums.SessionType;
import com.eacademics.server.enums.StudentVerificationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record ClassAttendanceReportResponse(
        FacultyClassResponse facultyClass,
        LocalDate fromDate,
        LocalDate toDate,
        int totalClasses,
        int liveOpenClasses,
        int eligibleStudentsCount,
        double averageAttendancePercentage,
        int belowThresholdCount,
        List<SessionColumn> sessions,
        List<DailySummary> dailySummaries,
        List<StudentRow> students) {

    public record SessionColumn(
            Long sessionId,
            LocalDate sessionDate,
            LocalTime scheduledStart,
            LocalTime scheduledEnd,
            SessionType sessionType,
            String roomLabel,
            String topicCovered,
            AttendanceSessionStatus status,
            int totalStudents,
            int attendedCount,
            int pendingCount,
            int absentCount,
            double presentPercentage) {
    }

    public record DailySummary(
            LocalDate date,
            int totalClasses,
            int totalRosterSlots,
            int totalStudentAttended,
            int totalAbsent,
            int pendingVerificationCount,
            double presentPercentage,
            List<SessionColumn> sessions) {
    }

    public record StudentMark(
            Long sessionId,
            LocalDate sessionDate,
            LocalTime scheduledStart,
            LocalTime scheduledEnd,
            SessionType sessionType,
            String roomLabel,
            String topicCovered,
            AttendanceSessionStatus sessionStatus,
            String state,
            boolean marked,
            Instant markedAt,
            String overrideReason) {
    }

    public record StudentRow(
            Long studentId,
            UUID userId,
            String displayName,
            String rollNumber,
            String registrationNumber,
            String departmentCode,
            String departmentName,
            String batchLabel,
            StudentVerificationStatus verificationStatus,
            int totalClasses,
            int attendedCount,
            int presentCount,
            int manualOverrideCount,
            int pendingVerificationCount,
            int absentCount,
            double attendancePercentage,
            boolean belowThreshold,
            List<StudentMark> marks) {
    }
}
