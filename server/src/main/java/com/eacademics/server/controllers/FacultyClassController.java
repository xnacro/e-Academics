package com.eacademics.server.controllers;

import com.eacademics.server.config.SecurityConfig;
import com.eacademics.server.dto.ClassEnrollmentResponse;
import com.eacademics.server.dto.CreateFacultyClassRequest;
import com.eacademics.server.dto.FacultyClassResponse;
import com.eacademics.server.dto.FacultyClassStatusRequest;
import com.eacademics.server.dto.JoinClassRequest;
import com.eacademics.server.dto.UpdateFacultyClassRequest;
import com.eacademics.server.services.FacultyClassService;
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
@RequestMapping("/api/faculty-classes")
public class FacultyClassController {

    private final FacultyClassService facultyClassService;

    public FacultyClassController(FacultyClassService facultyClassService) {
        this.facultyClassService = facultyClassService;
    }

    @PostMapping
    public ResponseEntity<FacultyClassResponse> createClass(@Valid @RequestBody CreateFacultyClassRequest request) {
        FacultyClassResponse created = facultyClassService.createClass(request);
        return ResponseEntity.created(URI.create("/api/faculty-classes/" + created.id())).body(created);
    }

    @GetMapping
    public List<FacultyClassResponse> listClasses(
            @RequestParam(required = false) Long facultyId,
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return facultyClassService.getAll(facultyId, activeOnly);
    }

    @GetMapping("/{id}")
    public FacultyClassResponse getClass(@PathVariable Long id) {
        return facultyClassService.getById(id);
    }

    @PutMapping("/{id}")
    public FacultyClassResponse updateClass(
            @PathVariable Long id,
            @Valid @RequestBody UpdateFacultyClassRequest request) {
        return facultyClassService.updateClass(id, request);
    }

    @PatchMapping("/{id}/status")
    public FacultyClassResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody FacultyClassStatusRequest request) {
        return facultyClassService.updateStatus(id, request);
    }

    @GetMapping("/for-student/{userId}")
    public List<FacultyClassResponse> visibleForStudent(
            @PathVariable UUID userId,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, userId);
        return facultyClassService.getVisibleClassesForStudent(userId);
    }

    @PostMapping("/join")
    public ResponseEntity<ClassEnrollmentResponse> joinClass(
            @Valid @RequestBody JoinClassRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, request.studentUserId());
        ClassEnrollmentResponse enrollment = facultyClassService.joinByCode(request);
        return ResponseEntity
                .created(URI.create("/api/faculty-classes/" + enrollment.facultyClassId() + "/students"))
                .body(enrollment);
    }

    @GetMapping("/{id}/students")
    public List<ClassEnrollmentResponse> enrolledStudents(@PathVariable Long id) {
        return facultyClassService.getEnrolledStudents(id);
    }
}
