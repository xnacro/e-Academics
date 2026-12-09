package com.eacademics.server.dto;

import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.TimetableSlot;
import com.eacademics.server.enums.SubjectType;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record TimetableSlotResponse(
        Long id,
        Long facultyClassId,
        String subjectName,
        String subjectCode,
        SubjectType subjectType,
        String joinCode,
        boolean openToDepartments,
        Long facultyId,
        UUID facultyUserId,
        String facultyDisplayName,
        Long semesterId,
        short semesterNumber,
        String semesterName,
        String academicYearLabel,
        String batchLabel,
        List<FacultyClassResponse.DepartmentTag> allowedDepartments,
        DayOfWeek dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        String roomLabel,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static TimetableSlotResponse from(TimetableSlot slot) {
        Objects.requireNonNull(slot, "slot");
        FacultyClass facultyClass = slot.getFacultyClass();
        Faculty faculty = facultyClass.getFaculty();
        Semester semester = facultyClass.getSemester();

        List<FacultyClassResponse.DepartmentTag> tags = facultyClass.getAllowedDepartments().stream()
                .map(dept -> new FacultyClassResponse.DepartmentTag(dept.getId(), dept.getCode(), dept.getName()))
                .sorted(Comparator.comparing(FacultyClassResponse.DepartmentTag::code))
                .toList();

        return new TimetableSlotResponse(
                slot.getId(),
                facultyClass.getId(),
                facultyClass.getSubjectName(),
                facultyClass.getSubjectCode(),
                facultyClass.getSubjectType(),
                facultyClass.getJoinCode(),
                facultyClass.isOpenToDepartments(),
                faculty.getId(),
                faculty.getUser().getId(),
                faculty.getUser().getDisplayName(),
                semester.getId(),
                semester.getSemesterNumber(),
                semester.getName(),
                semester.getAcademicYear().getLabel(),
                facultyClass.getBatchLabel(),
                tags,
                slot.getDayOfWeek(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getRoomLabel(),
                slot.isActive(),
                slot.getCreatedAt(),
                slot.getUpdatedAt());
    }
}
