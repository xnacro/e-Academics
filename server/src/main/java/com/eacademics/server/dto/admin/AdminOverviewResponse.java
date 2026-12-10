package com.eacademics.server.dto.admin;

/**
 * High-level governance metrics for the Admin Console dashboard.
 */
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
        long pendingFaculty,
        long totalStudents,
        long verifiedStudents,
        long pendingStudents,
        long activeClasses,
        long openAttendanceSessions) {
}
