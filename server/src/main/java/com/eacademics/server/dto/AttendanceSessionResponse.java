package com.eacademics.server.dto;

import com.eacademics.server.entity.AttendanceSession;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.TimetableSlot;
import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.enums.SessionType;
import com.eacademics.server.enums.SubjectType;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record AttendanceSessionResponse(
        Long id,
        Long facultyClassId,
        Long timetableSlotId,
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
        LocalDate sessionDate,
        LocalTime scheduledStart,
        LocalTime scheduledEnd,
        SessionType sessionType,
        String classModeLabel,
        String roomLabel,
        String topicCovered,
        Integer physicalHeadcount,
        String generatedOtp,
        Instant otpExpiresAt,
        double geofenceLat,
        double geofenceLng,
        int geofenceRadiusMeters,
        AttendanceSessionStatus status,
        Instant closedAt,
        Instant autoCloseAt,
        Instant createdAt,
        Instant updatedAt) {

    public static AttendanceSessionResponse from(AttendanceSession session) {
        return withOtp(session, null, null);
    }

    public static AttendanceSessionResponse from(AttendanceSession session, Duration maxOpenDuration) {
        return withOtp(session, null, maxOpenDuration);
    }

    public static AttendanceSessionResponse withOtp(AttendanceSession session, String generatedOtp) {
        return withOtp(session, generatedOtp, null);
    }

    public static AttendanceSessionResponse withOtp(
            AttendanceSession session,
            String generatedOtp,
            Duration maxOpenDuration) {
        Objects.requireNonNull(session, "session");
        FacultyClass facultyClass = session.getFacultyClass();
        Faculty faculty = facultyClass.getFaculty();
        Semester semester = facultyClass.getSemester();
        TimetableSlot slot = session.getTimetableSlot();

        List<FacultyClassResponse.DepartmentTag> tags = facultyClass.getAllowedDepartments().stream()
                .map(dept -> new FacultyClassResponse.DepartmentTag(dept.getId(), dept.getCode(), dept.getName()))
                .sorted(Comparator.comparing(FacultyClassResponse.DepartmentTag::code))
                .toList();

        String modeLabel = session.getSessionType() == SessionType.REGULAR ? "Normal (Regular)" : "Extra";
        Instant autoCloseAt = (session.getStatus() == AttendanceSessionStatus.OPEN
                && session.getCreatedAt() != null
                && maxOpenDuration != null
                && !maxOpenDuration.isZero()
                && !maxOpenDuration.isNegative())
                        ? session.getCreatedAt().plus(maxOpenDuration)
                        : null;

        return new AttendanceSessionResponse(
                session.getId(),
                facultyClass.getId(),
                slot == null ? null : slot.getId(),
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
                session.getSessionDate(),
                session.getScheduledStart(),
                session.getScheduledEnd(),
                session.getSessionType(),
                modeLabel,
                session.getRoomLabel(),
                session.getTopicCovered(),
                session.getPhysicalHeadcount(),
                generatedOtp,
                session.getOtpExpiresAt(),
                session.getGeofenceLat(),
                session.getGeofenceLng(),
                session.getGeofenceRadiusMeters(),
                session.getStatus(),
                session.getClosedAt(),
                autoCloseAt,
                session.getCreatedAt(),
                session.getUpdatedAt());
    }
}
