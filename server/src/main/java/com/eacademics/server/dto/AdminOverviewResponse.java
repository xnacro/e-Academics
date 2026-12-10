package com.eacademics.server.dto;

public record AdminOverviewResponse(
        long totalAccounts,
        long activeAccounts,
        long activeAdmins,
        long totalDepartments,
        long activeDepartments,
        long totalAcademicYears,
        long totalSemesters,
        long activeSemesters,
        long totalFaculty,
        long activeFaculty,
        long totalStudents,
        long verifiedStudents,
        long pendingStudents,
        long activeClasses,
        long openAttendanceSessions) {
}
