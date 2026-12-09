package com.eacademics.server.services;

import com.eacademics.server.dto.CreateSemesterRequest;
import com.eacademics.server.dto.SemesterResponse;
import com.eacademics.server.dto.SemesterStatusRequest;
import com.eacademics.server.dto.UpdateSemesterRequest;
import com.eacademics.server.entity.AcademicYear;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.AcademicYearRepository;
import com.eacademics.server.repository.SemesterRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SemesterService {

    private final SemesterRepository semesterRepository;
    private final AcademicYearRepository academicYearRepository;

    public SemesterService(
            SemesterRepository semesterRepository,
            AcademicYearRepository academicYearRepository) {
        this.semesterRepository = semesterRepository;
        this.academicYearRepository = academicYearRepository;
    }

    @Transactional
    public SemesterResponse create(CreateSemesterRequest request) {
        Objects.requireNonNull(request, "CreateSemesterRequest is required");
        AcademicYear year = academicYearRepository.findById(request.academicYearId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Academic year not found with id: " + request.academicYearId()));

        if (!year.isActive()) {
            throw new IllegalArgumentException("Cannot create semester under an inactive academic year");
        }
        validateDatesWithinAcademicYear(year, request.startDate(), request.endDate());

        short semesterNumber = Objects.requireNonNull(request.semesterNumber(), "Semester number is required");
        if (semesterRepository.existsByAcademicYearIdAndSemesterNumber(year.getId(), semesterNumber)) {
            throw new DuplicateResourceException(
                    "Semester " + semesterNumber + " already exists in academic year " + year.getLabel());
        }

        Semester semester = new Semester(year, semesterNumber, request.name(), request.startDate(), request.endDate());
        Semester saved = semesterRepository.saveAndFlush(semester);
        return SemesterResponse.from(saved);
    }

    public List<SemesterResponse> getAll(Long academicYearId, boolean activeOnly) {
        List<Semester> semesters;
        if (academicYearId != null) {
            if (academicYearId <= 0) {
                throw new IllegalArgumentException("Academic year id must be a positive number");
            }
            if (!academicYearRepository.existsById(academicYearId)) {
                throw new ResourceNotFoundException("Academic year not found with id: " + academicYearId);
            }
            semesters = semesterRepository.findByAcademicYearIdWithAcademicYear(academicYearId, activeOnly);
        } else {
            semesters = semesterRepository.findAllWithAcademicYear(activeOnly);
        }

        return semesters.stream()
                .map(SemesterResponse::from)
                .toList();
    }

    public SemesterResponse getById(Long id) {
        return SemesterResponse.from(findSemesterOrThrow(id));
    }

    @Transactional
    public SemesterResponse update(Long id, UpdateSemesterRequest request) {
        Objects.requireNonNull(request, "UpdateSemesterRequest is required");
        Semester semester = findSemesterOrThrow(id);
        AcademicYear year = semester.getAcademicYear();

        short semesterNumber = Objects.requireNonNull(request.semesterNumber(), "Semester number is required");
        // Check duplicate semester number before mutating managed entity to prevent premature Hibernate flush.
        if (semesterRepository.existsByAcademicYearIdAndSemesterNumberAndIdNot(year.getId(), semesterNumber, id)) {
            throw new DuplicateResourceException(
                    "Semester " + semesterNumber + " already exists in academic year " + year.getLabel());
        }

        validateDatesWithinAcademicYear(year, request.startDate(), request.endDate());
        semester.updateDetails(semesterNumber, request.name(), request.startDate(), request.endDate());

        Semester saved = semesterRepository.saveAndFlush(semester);
        return SemesterResponse.from(saved);
    }

    @Transactional
    public SemesterResponse updateStatus(Long id, SemesterStatusRequest request) {
        Objects.requireNonNull(request, "SemesterStatusRequest is required");
        Boolean active = Objects.requireNonNull(request.active(), "Active status is required");
        Semester semester = findSemesterOrThrow(id);

        semester.setActive(active);
        Semester saved = semesterRepository.saveAndFlush(semester);
        return SemesterResponse.from(saved);
    }

    private void validateDatesWithinAcademicYear(AcademicYear year, LocalDate startDate, LocalDate endDate) {
        Objects.requireNonNull(startDate, "Start date is required");
        Objects.requireNonNull(endDate, "End date is required");
        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("Semester end date must be after start date");
        }
        if (startDate.isBefore(year.getStartDate()) || endDate.isAfter(year.getEndDate())) {
            throw new IllegalArgumentException(
                    "Semester dates must fall within academic year "
                            + year.getLabel() + " (" + year.getStartDate() + " to " + year.getEndDate() + ")");
        }
    }

    private Semester findSemesterOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Semester id must be a positive number");
        }
        return semesterRepository.findByIdWithAcademicYear(id)
                .orElseThrow(() -> new ResourceNotFoundException("Semester not found with id: " + id));
    }
}
