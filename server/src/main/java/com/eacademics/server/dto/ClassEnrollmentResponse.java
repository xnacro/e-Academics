package com.eacademics.server.dto;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.ClassEnrollment;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Student;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.enums.SubjectType;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ClassEnrollmentResponse(
        Long id,
        Long facultyClassId,
        String subjectName,
        String subjectCode,
        SubjectType subjectType,
        String joinCode,
        String facultyDisplayName,
        Long studentId,
        UUID studentUserId,
        String studentDisplayName,
        String studentEmail,
        String rollNumber,
        String registrationNumber,
        String batchLabel,
        Long studentDepartmentId,
        String studentDepartmentCode,
        StudentVerificationStatus verificationStatus,
        boolean active,
        Instant joinedAt,
        Instant updatedAt) {

    public static ClassEnrollmentResponse from(ClassEnrollment enrollment) {
        Objects.requireNonNull(enrollment, "enrollment");
        FacultyClass facultyClass = enrollment.getFacultyClass();
        Student student = enrollment.getStudent();
        Account studentUser = student.getUser();
        Department studentDept = student.getDepartment();

        return new ClassEnrollmentResponse(
                enrollment.getId(),
                facultyClass.getId(),
                facultyClass.getSubjectName(),
                facultyClass.getSubjectCode(),
                facultyClass.getSubjectType(),
                facultyClass.getJoinCode(),
                facultyClass.getFaculty().getUser().getDisplayName(),
                student.getId(),
                studentUser.getId(),
                studentUser.getDisplayName(),
                studentUser.getPrimaryEmail(),
                student.getRollNumber(),
                student.getRegistrationNumber(),
                student.getBatchLabel(),
                studentDept.getId(),
                studentDept.getCode(),
                student.getVerificationStatus(),
                enrollment.isActive(),
                enrollment.getJoinedAt(),
                enrollment.getUpdatedAt());
    }
}
