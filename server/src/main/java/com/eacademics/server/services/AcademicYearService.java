package com.eacademics.server.services;

import com.eacademics.server.dto.AcademicYearResponse;
import com.eacademics.server.dto.AcademicYearStatusRequest;
import com.eacademics.server.dto.CreateAcademicYearRequest;
import com.eacademics.server.dto.UpdateAcademicYearRequest;
import com.eacademics.server.entity.AcademicYear;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.AcademicYearRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AcademicYearService {

    private final AcademicYearRepository academicYearRepository;

    public AcademicYearService(AcademicYearRepository academicYearRepository) {
        this.academicYearRepository = academicYearRepository;
    }

    @Transactional
    public AcademicYearResponse create(CreateAcademicYearRequest request) {
        Objects.requireNonNull(request, "CreateAcademicYearRequest is required");
        AcademicYear year = new AcademicYear(request.label(), request.startDate(), request.endDate());

        if (academicYearRepository.existsByLabel(year.getLabel())) {
            throw new DuplicateResourceException("Academic year already exists: " + year.getLabel());
        }

        if (Boolean.TRUE.equals(request.current())) {
            // Clear and flush the previous current year first so PostgreSQL's partial unique index
            // (WHERE is_current = TRUE) is never temporarily violated inside the transaction.
            clearExistingCurrentYear(null);
            year.markCurrent(true);
        }

        AcademicYear saved = academicYearRepository.saveAndFlush(year);
        return AcademicYearResponse.from(saved);
    }

    public List<AcademicYearResponse> getAll(boolean activeOnly) {
        List<AcademicYear> years = activeOnly
                ? academicYearRepository.findAllByActiveTrueOrderByStartDateDesc()
                : academicYearRepository.findAllByOrderByStartDateDesc();

        return years.stream()
                .map(AcademicYearResponse::from)
                .toList();
    }

    public AcademicYearResponse getCurrent() {
        AcademicYear current = academicYearRepository.findByCurrentTrue()
                .orElseThrow(() -> new ResourceNotFoundException("No current academic year is configured"));
        return AcademicYearResponse.from(current);
    }

    public AcademicYearResponse getById(Long id) {
        return AcademicYearResponse.from(findAcademicYearOrThrow(id));
    }

    @Transactional
    public AcademicYearResponse update(Long id, UpdateAcademicYearRequest request) {
        Objects.requireNonNull(request, "UpdateAcademicYearRequest is required");
        AcademicYear year = findAcademicYearOrThrow(id);

        String candidateLabel = request.label() == null ? "" : request.label().strip();
        if (!candidateLabel.isEmpty() && academicYearRepository.existsByLabelAndIdNot(candidateLabel, id)) {
            throw new DuplicateResourceException("Academic year already exists: " + candidateLabel);
        }

        year.updateDetails(request.label(), request.startDate(), request.endDate());
        AcademicYear saved = academicYearRepository.saveAndFlush(year);
        return AcademicYearResponse.from(saved);
    }

    @Transactional
    public AcademicYearResponse setCurrent(Long id) {
        AcademicYear target = findAcademicYearOrThrow(id);
        if (target.isCurrent() && target.isActive()) {
            return AcademicYearResponse.from(target);
        }

        clearExistingCurrentYear(target.getId());
        target.markCurrent(true);
        AcademicYear saved = academicYearRepository.saveAndFlush(target);
        return AcademicYearResponse.from(saved);
    }

    @Transactional
    public AcademicYearResponse updateStatus(Long id, AcademicYearStatusRequest request) {
        Objects.requireNonNull(request, "AcademicYearStatusRequest is required");
        Boolean active = Objects.requireNonNull(request.active(), "Active status is required");
        AcademicYear year = findAcademicYearOrThrow(id);

        year.setActive(active);
        AcademicYear saved = academicYearRepository.saveAndFlush(year);
        return AcademicYearResponse.from(saved);
    }

    private void clearExistingCurrentYear(Long excludeId) {
        academicYearRepository.findByCurrentTrue()
                .filter(existing -> !Objects.equals(existing.getId(), excludeId))
                .ifPresent(existing -> {
                    existing.markCurrent(false);
                    academicYearRepository.saveAndFlush(existing);
                });
    }

    private AcademicYear findAcademicYearOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Academic year id must be a positive number");
        }
        return academicYearRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Academic year not found with id: " + id));
    }
}
