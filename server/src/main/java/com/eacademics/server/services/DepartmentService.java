package com.eacademics.server.services;

import com.eacademics.server.dto.CreateDepartmentRequest;
import com.eacademics.server.dto.DepartmentResponse;
import com.eacademics.server.dto.DepartmentStatusRequest;
import com.eacademics.server.dto.UpdateDepartmentRequest;
import com.eacademics.server.entity.Department;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.DepartmentRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public DepartmentService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    @Transactional
    public DepartmentResponse create(CreateDepartmentRequest request) {
        Objects.requireNonNull(request, "CreateDepartmentRequest is required");

        // Validate and normalize fields in memory before issuing duplicate-check SQL queries.
        Department department = new Department(request.code(), request.name(), request.description());

        if (departmentRepository.existsByCodeIgnoreCase(department.getCode())) {
            throw new DuplicateResourceException("Department code already exists: " + department.getCode());
        }
        if (departmentRepository.existsByNameIgnoreCase(department.getName())) {
            throw new DuplicateResourceException("Department name already exists: " + department.getName());
        }

        Department saved = departmentRepository.saveAndFlush(department);
        return DepartmentResponse.from(saved);
    }

    public List<DepartmentResponse> getAll(boolean activeOnly) {
        List<Department> departments = activeOnly
                ? departmentRepository.findAllByActiveTrueOrderByNameAsc()
                : departmentRepository.findAllByOrderByNameAsc();

        return departments.stream()
                .map(DepartmentResponse::from)
                .toList();
    }

    public DepartmentResponse getById(Long id) {
        return DepartmentResponse.from(findDepartmentOrThrow(id));
    }

    @Transactional
    public DepartmentResponse update(Long id, UpdateDepartmentRequest request) {
        Objects.requireNonNull(request, "UpdateDepartmentRequest is required");
        Department department = findDepartmentOrThrow(id);

        // Check duplicate name before mutating the managed entity so Hibernate auto-flush
        // does not fire a premature SQL UPDATE before our custom check throws 409.
        String candidateName = request.name() == null ? "" : request.name().strip();
        if (!candidateName.isEmpty() && departmentRepository.existsByNameIgnoreCaseAndIdNot(candidateName, id)) {
            throw new DuplicateResourceException("Department name already exists: " + candidateName);
        }

        department.updateDetails(request.name(), request.description());
        Department saved = departmentRepository.saveAndFlush(department);
        return DepartmentResponse.from(saved);
    }

    @Transactional
    public DepartmentResponse updateStatus(Long id, DepartmentStatusRequest request) {
        Objects.requireNonNull(request, "DepartmentStatusRequest is required");
        Boolean active = Objects.requireNonNull(request.active(), "Active status is required");
        Department department = findDepartmentOrThrow(id);

        department.setActive(active);
        Department saved = departmentRepository.saveAndFlush(department);
        return DepartmentResponse.from(saved);
    }

    private Department findDepartmentOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Department id must be a positive number");
        }
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));
    }
}