package com.eacademics.server.dto;

import com.eacademics.server.entity.AcademicYear;
import com.eacademics.server.entity.Semester;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

public record SemesterResponse(
        Long id,
        Long academicYearId,
        String academicYearLabel,
        short semesterNumber,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static SemesterResponse from(Semester semester) {
        Objects.requireNonNull(semester, "semester");
        AcademicYear academicYear = semester.getAcademicYear();
        return new SemesterResponse(
                semester.getId(),
                academicYear.getId(),
                academicYear.getLabel(),
                semester.getSemesterNumber(),
                semester.getName(),
                semester.getStartDate(),
                semester.getEndDate(),
                semester.isActive(),
                semester.getCreatedAt(),
                semester.getUpdatedAt());
    }
}
