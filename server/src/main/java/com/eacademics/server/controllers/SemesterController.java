package com.eacademics.server.controllers;

import com.eacademics.server.dto.CreateSemesterRequest;
import com.eacademics.server.dto.SemesterResponse;
import com.eacademics.server.dto.SemesterStatusRequest;
import com.eacademics.server.dto.UpdateSemesterRequest;
import com.eacademics.server.services.SemesterService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/semesters")
public class SemesterController {

    private final SemesterService semesterService;

    public SemesterController(SemesterService semesterService) {
        this.semesterService = semesterService;
    }

    @PostMapping
    public ResponseEntity<SemesterResponse> create(@Valid @RequestBody CreateSemesterRequest request) {
        SemesterResponse created = semesterService.create(request);
        return ResponseEntity.created(URI.create("/api/semesters/" + created.id())).body(created);
    }

    @GetMapping
    public List<SemesterResponse> getAll(
            @RequestParam(required = false) Long academicYearId,
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return semesterService.getAll(academicYearId, activeOnly);
    }

    @GetMapping("/{id}")
    public SemesterResponse getById(@PathVariable Long id) {
        return semesterService.getById(id);
    }

    @PutMapping("/{id}")
    public SemesterResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateSemesterRequest request) {
        return semesterService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public SemesterResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody SemesterStatusRequest request) {
        return semesterService.updateStatus(id, request);
    }
}
