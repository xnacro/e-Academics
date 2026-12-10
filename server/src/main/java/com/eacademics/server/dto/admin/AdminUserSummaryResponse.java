package com.eacademics.server.dto.admin;

import com.eacademics.server.entity.Account;
import com.eacademics.server.enums.FacultyVerificationStatus;
import com.eacademics.server.enums.StudentVerificationStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Campus user summary displayed in Admin governance screens (isolated from Admin operators).
 */
public record AdminUserSummaryResponse(
        UUID userId,
        String email,
        boolean emailVerified,
        String username,
        String displayName,
        Account.Status accountStatus,
        String collegeName,
        String branch,
        String phoneNumber,
        String avatarUrl,
        boolean faculty,
        Long facultyId,
        String facultyDepartmentCode,
        boolean facultyActive,
        FacultyVerificationStatus facultyVerificationStatus,
        boolean student,
        Long studentId,
        String studentRollNumber,
        String studentRegistrationNumber,
        String studentBatchLabel,
        String studentDepartmentCode,
        StudentVerificationStatus studentVerificationStatus,
        boolean cr,
        boolean studentActive,
        Instant createdAt,
        Instant lastLoginAt) {
}
