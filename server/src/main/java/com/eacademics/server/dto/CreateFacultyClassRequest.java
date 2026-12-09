package com.eacademics.server.dto;

import com.eacademics.server.enums.SubjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record CreateFacultyClassRequest(
        @NotNull(message = "Faculty id is required")
        Long facultyId,

        @NotNull(message = "Semester id is required")
        Long semesterId,

        @NotEmpty(message = "At least one department id is required")
        Set<@NotNull(message = "Department id cannot be null") Long> departmentIds,

        @Size(max = 20, message = "Batch label cannot exceed 20 characters")
        String batchLabel,

        @NotBlank(message = "Subject name is required")
        @Size(max = 150, message = "Subject name cannot exceed 150 characters")
        String subjectName,

        @Size(max = 30, message = "Subject code cannot exceed 30 characters")
        String subjectCode,

        SubjectType subjectType,

        @Size(max = 20, message = "Join code cannot exceed 20 characters")
        String joinCode,

        Boolean openToDepartments) {
}
