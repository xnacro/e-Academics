package com.eacademics.server.dto;

import com.eacademics.server.enums.AttendanceStatus;
import com.eacademics.server.enums.StudentVerificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SessionAttendanceSheetResponse(
        AttendanceSessionResponse session,
        long presentCount,
        long pendingVerificationCount,
        long absentCount,
        long notMarkedCount,
        long totalRosterCount,
        List<StudentEntry> presentStudents,
        List<StudentEntry> absentStudents) {

    public record StudentEntry(
            Long studentId,
            UUID studentUserId,
            String displayName,
            String rollNumber,
            String registrationNumber,
            String batchLabel,
            String departmentCode,
            StudentVerificationStatus studentVerificationStatus,
            AttendanceStatus status,
            boolean marked,
            Double distanceFromCampusMeters,
            boolean gpsVerified,
            boolean otpVerified,
            Instant markedAt,
            String overrideReason) {}
}
