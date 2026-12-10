package com.eacademics.server.controllers;

import com.eacademics.server.config.SecurityConfig;
import com.eacademics.server.dto.CreateFacultyRequest;
import com.eacademics.server.dto.FacultyResponse;
import com.eacademics.server.dto.FacultySelfRequest;
import com.eacademics.server.dto.FacultyStatusRequest;
import com.eacademics.server.dto.UpdateFacultyRequest;
import com.eacademics.server.services.FacultyService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/faculty")
public class FacultyController {

    private final FacultyService facultyService;

    public FacultyController(FacultyService facultyService) {
        this.facultyService = facultyService;
    }

    @PostMapping("/request")
    public ResponseEntity<FacultyResponse> submitSelfRequest(
            @Valid @RequestBody FacultySelfRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        FacultyResponse created = facultyService.submitSelfRequest(userId, request);
        return ResponseEntity.created(URI.create("/api/faculty/" + created.id())).body(created);
    }

    @PutMapping("/request")
    public FacultyResponse updateSelfRequest(
            @Valid @RequestBody FacultySelfRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return facultyService.updateSelfRequest(UUID.fromString(jwt.getSubject()), request);
    }

    @DeleteMapping("/request")
    public ResponseEntity<Void> cancelSelfRequest(@AuthenticationPrincipal Jwt jwt) {
        facultyService.cancelSelfRequest(UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    public ResponseEntity<FacultyResponse> create(
            @Valid @RequestBody CreateFacultyRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID actorAdminId = extractAdminIdIfPresent(jwt);
        FacultyResponse created = facultyService.create(request, actorAdminId);
        return ResponseEntity.created(URI.create("/api/faculty/" + created.id())).body(created);
    }

    private static UUID extractAdminIdIfPresent(Jwt jwt) {
        if (jwt != null && "ADMIN".equals(jwt.getClaimAsString("token_type")) && jwt.getSubject() != null) {
            return UUID.fromString(jwt.getSubject());
        }
        return null;
    }

    @GetMapping
    public List<FacultyResponse> getAll(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return facultyService.getAll(departmentId, activeOnly);
    }

    @GetMapping("/{id}")
    public FacultyResponse getById(@PathVariable Long id) {
        return facultyService.getById(id);
    }

    @GetMapping("/by-user/{userId}")
    public FacultyResponse getByUserId(@PathVariable UUID userId, @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, userId);
        return facultyService.getByUserId(userId);
    }

    @PutMapping("/{id}")
    public FacultyResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateFacultyRequest request) {
        return facultyService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public FacultyResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody FacultyStatusRequest request) {
        return facultyService.updateStatus(id, request);
    }
}
