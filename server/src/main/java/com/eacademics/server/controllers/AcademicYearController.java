package com.eacademics.server.controllers;

import com.eacademics.server.dto.AcademicYearResponse;
import com.eacademics.server.dto.AcademicYearStatusRequest;
import com.eacademics.server.dto.CreateAcademicYearRequest;
import com.eacademics.server.dto.UpdateAcademicYearRequest;
import com.eacademics.server.services.AcademicYearService;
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
@RequestMapping("/api/academic-years")
public class AcademicYearController {

    private final AcademicYearService academicYearService;

    public AcademicYearController(AcademicYearService academicYearService) {
        this.academicYearService = academicYearService;
    }

    @PostMapping
    public ResponseEntity<AcademicYearResponse> create(@Valid @RequestBody CreateAcademicYearRequest request) {
        AcademicYearResponse created = academicYearService.create(request);
        return ResponseEntity.created(URI.create("/api/academic-years/" + created.id())).body(created);
    }

    @GetMapping
    public List<AcademicYearResponse> getAll(@RequestParam(defaultValue = "true") boolean activeOnly) {
        return academicYearService.getAll(activeOnly);
    }

    @GetMapping("/current")
    public AcademicYearResponse getCurrent() {
        return academicYearService.getCurrent();
    }

    @GetMapping("/{id}")
    public AcademicYearResponse getById(@PathVariable Long id) {
        return academicYearService.getById(id);
    }

    @PutMapping("/{id}")
    public AcademicYearResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAcademicYearRequest request) {
        return academicYearService.update(id, request);
    }

    @PatchMapping("/{id}/set-current")
    public AcademicYearResponse setCurrent(@PathVariable Long id) {
        return academicYearService.setCurrent(id);
    }

    @PatchMapping("/{id}/status")
    public AcademicYearResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody AcademicYearStatusRequest request) {
        return academicYearService.updateStatus(id, request);
    }
}
