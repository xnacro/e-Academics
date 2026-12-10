package com.eacademics.server.dto;

import com.eacademics.server.enums.StudentVerificationStatus;
import java.util.List;
import java.util.UUID;

public record CallerAccessResponse(
        UUID userId,
        String email,
        String username,
        String displayName,
        boolean admin,
        boolean superAdmin,
        boolean faculty,
        Long facultyId,
        boolean student,
        Long studentId,
        StudentVerificationStatus studentVerificationStatus,
        boolean cr,
        List<String> roles) {
}
