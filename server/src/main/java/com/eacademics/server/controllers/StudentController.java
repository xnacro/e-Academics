package com.eacademics.server.controllers;

import com.eacademics.server.config.SecurityConfig;
import com.eacademics.server.dto.CreateStudentRequest;
import com.eacademics.server.dto.StudentResponse;
import com.eacademics.server.dto.StudentVerificationLogResponse;
import com.eacademics.server.dto.UpdateStudentRequest;
import com.eacademics.server.dto.VerifyStudentRequest;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.services.StudentService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @PostMapping
    public ResponseEntity<StudentResponse> submitEnrollment(
            @Valid @RequestBody CreateStudentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, request.userId());
        StudentResponse created = studentService.submitEnrollment(request);
        return ResponseEntity.created(URI.create("/api/students/" + created.id())).body(created);
    }

    @GetMapping
    public List<StudentResponse> listStudents(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long semesterId,
            @RequestParam(required = false) StudentVerificationStatus status,
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return studentService.getAll(departmentId, semesterId, status, activeOnly);
    }

    @GetMapping("/{id}")
    public StudentResponse getStudent(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        StudentResponse student = studentService.getById(id);
        SecurityConfig.requireSelfOrElevated(jwt, student.userId());
        return student;
    }

    @GetMapping("/by-user/{userId}")
    public StudentResponse getStudentByUser(@PathVariable UUID userId, @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, userId);
        return studentService.getByUserId(userId);
    }

    @PutMapping("/{id}")
    public StudentResponse updatePending(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStudentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        StudentResponse existing = studentService.getById(id);
        SecurityConfig.requireSelfOrElevated(jwt, existing.userId());
        return studentService.updatePending(id, request);
    }

    @PatchMapping("/{id}/verify")
    public StudentResponse verifyOrReject(
            @PathVariable Long id,
            @Valid @RequestBody VerifyStudentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID actorAdminId = extractAdminIdIfPresent(jwt);
        UUID requesterUserId = SecurityConfig.extractCampusRequesterIfNotAdmin(jwt);
        return studentService.verifyOrReject(id, request, actorAdminId, requesterUserId);
    }

    private static UUID extractAdminIdIfPresent(Jwt jwt) {
        if (jwt != null && "ADMIN".equals(jwt.getClaimAsString("token_type")) && jwt.getSubject() != null) {
            return UUID.fromString(jwt.getSubject());
        }
        return null;
    }

    @GetMapping("/{id}/verification-logs")
    public List<StudentVerificationLogResponse> verificationLogs(@PathVariable Long id) {
        return studentService.getVerificationLogs(id);
    }
}
