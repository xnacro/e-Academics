package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.AttendanceRecord;
import com.eacademics.server.entity.AttendanceSession;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Student;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.AttendanceStatus;
import com.eacademics.server.enums.SessionType;
import com.eacademics.server.enums.StudentVerificationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

public record AttendanceRecordResponse(
        Long id,
        Long sessionId,
        LocalDate sessionDate,
        LocalTime scheduledStart,
        LocalTime scheduledEnd,
        SessionType sessionType,
        String classModeLabel,
        Long facultyClassId,
        String subjectName,
        String subjectCode,
        Long studentId,
        UUID studentUserId,
        String studentDisplayName,
        String rollNumber,
        String registrationNumber,
        String batchLabel,
        Long departmentId,
        String departmentCode,
        StudentVerificationStatus studentVerificationStatus,
        AttendanceStatus status,
        Double distanceFromCampusMeters,
        Double gpsAccuracyMeters,
        boolean gpsVerified,
        boolean otpVerified,
        short otpAttempts,
        Instant markedAt,
        UUID overriddenByUserId,
        UUID overriddenByAdminId,
        String overriddenByName,
        String overrideReason,
        Instant updatedAt) {

    public static AttendanceRecordResponse from(AttendanceRecord record) {
        Objects.requireNonNull(record, "record");
        AttendanceSession session = record.getSession();
        FacultyClass facultyClass = session.getFacultyClass();
        Student student = record.getStudent();
        Account studentUser = student.getUser();
        Department dept = student.getDepartment();
        Account overriddenBy = record.getOverriddenBy();
        Admin overriddenByAdmin = record.getOverriddenByAdmin();
        String overriddenByName = overriddenByAdmin != null
                ? overriddenByAdmin.getDisplayName()
                : (overriddenBy == null ? null : overriddenBy.getDisplayName());
        String modeLabel = session.getSessionType() == SessionType.REGULAR ? "Normal (Regular)" : "Extra";

        return new AttendanceRecordResponse(
                record.getId(),
                session.getId(),
                session.getSessionDate(),
                session.getScheduledStart(),
                session.getScheduledEnd(),
                session.getSessionType(),
                modeLabel,
                facultyClass.getId(),
                facultyClass.getSubjectName(),
                facultyClass.getSubjectCode(),
                student.getId(),
                studentUser.getId(),
                studentUser.getDisplayName(),
                student.getRollNumber(),
                student.getRegistrationNumber(),
                student.getBatchLabel(),
                dept.getId(),
                dept.getCode(),
                student.getVerificationStatus(),
                record.getStatus(),
                record.getDistanceFromCampusMeters(),
                record.getGpsAccuracyMeters(),
                record.isGpsVerified(),
                record.isOtpVerified(),
                record.getOtpAttempts(),
                record.getMarkedAt(),
                overriddenBy == null ? null : overriddenBy.getId(),
                overriddenByAdmin == null ? null : overriddenByAdmin.getId(),
                overriddenByName,
                record.getOverrideReason(),
                record.getUpdatedAt());
    }

    public static AttendanceRecordResponse missedClosedSession(AttendanceSession session, Student student) {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(student, "student");
        FacultyClass facultyClass = session.getFacultyClass();
        Account studentUser = student.getUser();
        Department dept = student.getDepartment();
        String modeLabel = session.getSessionType() == SessionType.REGULAR ? "Normal (Regular)" : "Extra";

        return new AttendanceRecordResponse(
                -session.getId(),
                session.getId(),
                session.getSessionDate(),
                session.getScheduledStart(),
                session.getScheduledEnd(),
                session.getSessionType(),
                modeLabel,
                facultyClass.getId(),
                facultyClass.getSubjectName(),
                facultyClass.getSubjectCode(),
                student.getId(),
                studentUser.getId(),
                studentUser.getDisplayName(),
                student.getRollNumber(),
                student.getRegistrationNumber(),
                student.getBatchLabel(),
                dept.getId(),
                dept.getCode(),
                student.getVerificationStatus(),
                AttendanceStatus.ABSENT,
                null,
                null,
                false,
                false,
                (short) 0,
                session.getClosedAt(),
                null,
                null,
                null,
                "Not marked before session closed",
                session.getClosedAt());
    }
}
