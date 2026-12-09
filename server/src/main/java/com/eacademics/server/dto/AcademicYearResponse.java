package com.eacademics.server.dto;

import com.eacademics.server.entity.AcademicYear;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

public record AcademicYearResponse(
        Long id,
        String label,
        LocalDate startDate,
        LocalDate endDate,
        boolean current,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static AcademicYearResponse from(AcademicYear year) {
        Objects.requireNonNull(year, "academicYear");
        return new AcademicYearResponse(
                year.getId(),
                year.getLabel(),
                year.getStartDate(),
                year.getEndDate(),
                year.isCurrent(),
                year.isActive(),
                year.getCreatedAt(),
                year.getUpdatedAt());
    }
}
