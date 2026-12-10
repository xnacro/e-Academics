package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.enums.StudentVerificationStatus;
import java.time.Instant;
import java.util.UUID;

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
        boolean admin,
        boolean superAdmin,
        Long adminRecordId,
        boolean faculty,
        Long facultyId,
        String facultyDepartmentCode,
        boolean facultyActive,
        boolean student,
        Long studentId,
        String studentRollNumber,
        String studentBatchLabel,
        String studentDepartmentCode,
        StudentVerificationStatus studentVerificationStatus,
        boolean cr,
        boolean studentActive,
        Instant createdAt,
        Instant lastLoginAt) {
}
