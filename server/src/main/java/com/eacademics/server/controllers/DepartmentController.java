package com.eacademics.server.controllers;

import com.eacademics.server.dto.CreateDepartmentRequest;
import com.eacademics.server.dto.DepartmentResponse;
import com.eacademics.server.dto.DepartmentStatusRequest;
import com.eacademics.server.dto.UpdateDepartmentRequest;
import com.eacademics.server.services.DepartmentService;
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
@RequestMapping("/api/departments")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @PostMapping
    public ResponseEntity<DepartmentResponse> create(@Valid @RequestBody CreateDepartmentRequest request) {
        DepartmentResponse created = departmentService.create(request);
        return ResponseEntity.created(URI.create("/api/departments/" + created.id())).body(created);
    }

    @GetMapping
    public List<DepartmentResponse> getAll(@RequestParam(defaultValue = "true") boolean activeOnly) {
        return departmentService.getAll(activeOnly);
    }

    @GetMapping("/{id}")
    public DepartmentResponse getById(@PathVariable Long id) {
        return departmentService.getById(id);
    }

    @PutMapping("/{id}")
    public DepartmentResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDepartmentRequest request) {
        return departmentService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public DepartmentResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody DepartmentStatusRequest request) {
        return departmentService.updateStatus(id, request);
    }
}
