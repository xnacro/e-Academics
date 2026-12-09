package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.enums.SubjectType;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record FacultyClassResponse(
        Long id,
        Long facultyId,
        UUID facultyUserId,
        String facultyDisplayName,
        String facultyEmail,
        String facultyEmployeeCode,
        Long facultyDepartmentId,
        String facultyDepartmentCode,
        Long semesterId,
        short semesterNumber,
        String semesterName,
        Long academicYearId,
        String academicYearLabel,
        List<DepartmentTag> allowedDepartments,
        String batchLabel,
        String subjectName,
        String subjectCode,
        SubjectType subjectType,
        String joinCode,
        boolean openToDepartments,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public record DepartmentTag(Long id, String code, String name) {
    }

    public static FacultyClassResponse from(FacultyClass facultyClass) {
        Objects.requireNonNull(facultyClass, "facultyClass");
        Faculty faculty = facultyClass.getFaculty();
        Account facultyUser = faculty.getUser();
        Department facultyDepartment = faculty.getDepartment();
        Semester semester = facultyClass.getSemester();

        List<DepartmentTag> tags = facultyClass.getAllowedDepartments().stream()
                .map(dept -> new DepartmentTag(dept.getId(), dept.getCode(), dept.getName()))
                .sorted(Comparator.comparing(DepartmentTag::code))
                .toList();

        return new FacultyClassResponse(
                facultyClass.getId(),
                faculty.getId(),
                facultyUser.getId(),
                facultyUser.getDisplayName(),
                facultyUser.getPrimaryEmail(),
                faculty.getEmployeeCode(),
                facultyDepartment.getId(),
                facultyDepartment.getCode(),
                semester.getId(),
                semester.getSemesterNumber(),
                semester.getName(),
                semester.getAcademicYear().getId(),
                semester.getAcademicYear().getLabel(),
                tags,
                facultyClass.getBatchLabel(),
                facultyClass.getSubjectName(),
                facultyClass.getSubjectCode(),
                facultyClass.getSubjectType(),
                facultyClass.getJoinCode(),
                facultyClass.isOpenToDepartments(),
                facultyClass.isActive(),
                facultyClass.getCreatedAt(),
                facultyClass.getUpdatedAt());
    }
}
