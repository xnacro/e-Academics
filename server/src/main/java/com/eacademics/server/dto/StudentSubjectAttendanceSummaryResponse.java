package com.eacademics.server.dto;

import com.eacademics.server.enums.SubjectType;

public record StudentSubjectAttendanceSummaryResponse(
        Long facultyClassId,
        String subjectName,
        String subjectCode,
        SubjectType subjectType,
        long totalSessionsRecorded,
        long presentCount,
        long pendingVerificationCount,
        long manualOverrideCount,
        long absentCount,
        double attendancePercentage) {
}
