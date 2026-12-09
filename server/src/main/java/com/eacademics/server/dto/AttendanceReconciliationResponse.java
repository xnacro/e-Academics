package com.eacademics.server.dto;

public record AttendanceReconciliationResponse(
        AttendanceSessionResponse session,
        long presentCount,
        long pendingVerificationCount,
        long manualOverrideCount,
        long absentCount,
        long totalRecords,
        Integer physicalHeadcount,
        Long headcountVariance) {
}
