package com.eacademics.server.services;

import com.eacademics.server.dto.CreateTimetableSlotRequest;
import com.eacademics.server.dto.TimetableSlotResponse;
import com.eacademics.server.dto.TimetableSlotStatusRequest;
import com.eacademics.server.dto.UpdateTimetableSlotRequest;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.FacultyClass;
import com.eacademics.server.entity.Student;
import com.eacademics.server.entity.TimetableSlot;
import com.eacademics.server.exception.DuplicateResourceException;
import com.eacademics.server.exception.ResourceNotFoundException;
import com.eacademics.server.repository.FacultyClassRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.repository.TimetableSlotRepository;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TimetableSlotService {

    private static final Comparator<TimetableSlot> CHRONOLOGICAL_ORDER = Comparator
            .comparing(TimetableSlot::getDayOfWeek)
            .thenComparing(TimetableSlot::getStartTime)
            .thenComparing(TimetableSlot::getId);

    private final TimetableSlotRepository timetableSlotRepository;
    private final FacultyClassRepository facultyClassRepository;
    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;

    public TimetableSlotService(
            TimetableSlotRepository timetableSlotRepository,
            FacultyClassRepository facultyClassRepository,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository) {
        this.timetableSlotRepository = timetableSlotRepository;
        this.facultyClassRepository = facultyClassRepository;
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
    }

    @Transactional
    public TimetableSlotResponse createSlot(CreateTimetableSlotRequest request) {
        return createSlot(request, null);
    }

    @Transactional
    public TimetableSlotResponse createSlot(CreateTimetableSlotRequest request, UUID requesterUserId) {
        Objects.requireNonNull(request, "CreateTimetableSlotRequest is required");
        FacultyClass facultyClass = findActiveFacultyClass(request.facultyClassId());
        if (requesterUserId != null && !facultyClass.getFaculty().getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only create timetable slots for your own classes");
        }

        TimetableSlot candidate = new TimetableSlot(
                facultyClass,
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                request.roomLabel());

        validateNoFacultyTimeConflict(
                facultyClass.getFaculty().getId(),
                facultyClass.getId(),
                candidate.getDayOfWeek(),
                candidate.getStartTime(),
                candidate.getEndTime(),
                null);

        TimetableSlot saved = timetableSlotRepository.saveAndFlush(candidate);
        return TimetableSlotResponse.from(saved);
    }

    /**
     * Used by AttendanceSession creation (Stage C) when faculty starts a regular lecture
     * and chooses "save to weekly routine", avoiding duplicates for matching class slots.
     */
    @Transactional
    public TimetableSlot ensureSlotForSession(
            FacultyClass facultyClass,
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            String roomLabel) {
        Objects.requireNonNull(facultyClass, "Faculty class is required");
        if (!facultyClass.isActive()) {
            throw new IllegalArgumentException("Cannot add routine slot for an inactive class");
        }
        TimetableSlot candidate = new TimetableSlot(facultyClass, dayOfWeek, startTime, endTime, roomLabel);

        List<TimetableSlot> overlaps = timetableSlotRepository.findActiveConflictsForFaculty(
                facultyClass.getFaculty().getId(),
                candidate.getDayOfWeek(),
                candidate.getStartTime(),
                candidate.getEndTime());

        for (TimetableSlot existing : overlaps) {
            if (existing.getFacultyClass().getId().equals(facultyClass.getId())) {
                if (existing.getRoomLabel() == null && candidate.getRoomLabel() != null) {
                    existing.setRoomLabel(candidate.getRoomLabel());
                    return timetableSlotRepository.saveAndFlush(existing);
                }
                return existing;
            }
            throw buildConflictException(existing, candidate.getDayOfWeek(), facultyClass.getId());
        }

        return timetableSlotRepository.saveAndFlush(candidate);
    }

    public List<TimetableSlotResponse> getAll(
            Long facultyId,
            Long facultyClassId,
            DayOfWeek dayOfWeek,
            boolean activeOnly) {
        return getAll(facultyId, facultyClassId, dayOfWeek, activeOnly, null);
    }

    public List<TimetableSlotResponse> getAll(
            Long facultyId,
            Long facultyClassId,
            DayOfWeek dayOfWeek,
            boolean activeOnly,
            UUID requesterUserId) {
        Long scopedFacultyId = resolveScopedFacultyId(facultyId, facultyClassId, requesterUserId);
        List<TimetableSlot> slots;
        if (facultyClassId != null) {
            if (facultyClassId <= 0) {
                throw new IllegalArgumentException("Faculty class id must be a positive number");
            }
            if (!facultyClassRepository.existsById(facultyClassId)) {
                throw new ResourceNotFoundException("Faculty class not found with id: " + facultyClassId);
            }
            slots = timetableSlotRepository.findByFacultyClassIdWithDetails(facultyClassId, activeOnly);
        } else if (scopedFacultyId != null) {
            if (scopedFacultyId <= 0) {
                throw new IllegalArgumentException("Faculty id must be a positive number");
            }
            if (!facultyRepository.existsById(scopedFacultyId)) {
                throw new ResourceNotFoundException("Faculty not found with id: " + scopedFacultyId);
            }
            slots = timetableSlotRepository.findByFacultyIdWithDetails(scopedFacultyId, activeOnly);
        } else {
            slots = timetableSlotRepository.findAllWithDetails(activeOnly);
        }

        return slots.stream()
                .filter(slot -> dayOfWeek == null || slot.getDayOfWeek() == dayOfWeek)
                .sorted(CHRONOLOGICAL_ORDER)
                .map(TimetableSlotResponse::from)
                .toList();
    }

    public TimetableSlotResponse getById(Long id) {
        return getById(id, null);
    }

    public TimetableSlotResponse getById(Long id, UUID requesterUserId) {
        TimetableSlot slot = findSlotOrThrow(id);
        verifySlotOwnerIfCampus(slot, requesterUserId, "view this timetable slot");
        return TimetableSlotResponse.from(slot);
    }

    public List<TimetableSlotResponse> getRoutineForStudent(UUID studentUserId, DayOfWeek dayOfWeek) {
        Student student = findActiveStudentByUserId(studentUserId);
        List<TimetableSlot> slots = timetableSlotRepository.findVisibleForStudent(
                student.getId(),
                student.getDepartment().getId(),
                student.getSemester().getId(),
                student.getBatchLabel());

        return slots.stream()
                .filter(slot -> dayOfWeek == null || slot.getDayOfWeek() == dayOfWeek)
                .sorted(CHRONOLOGICAL_ORDER)
                .map(TimetableSlotResponse::from)
                .toList();
    }

    @Transactional
    public TimetableSlotResponse updateSlot(Long id, UpdateTimetableSlotRequest request) {
        return updateSlot(id, request, null);
    }

    @Transactional
    public TimetableSlotResponse updateSlot(Long id, UpdateTimetableSlotRequest request, UUID requesterUserId) {
        Objects.requireNonNull(request, "UpdateTimetableSlotRequest is required");
        TimetableSlot slot = findSlotOrThrow(id);
        verifySlotOwnerIfCampus(slot, requesterUserId, "update this timetable slot");

        if (!request.endTime().isAfter(request.startTime())) {
            throw new IllegalArgumentException("End time must be after start time");
        }
        TimetableSlot.normalizeRoomLabel(request.roomLabel());

        if (slot.isActive()) {
            validateNoFacultyTimeConflict(
                    slot.getFacultyClass().getFaculty().getId(),
                    slot.getFacultyClass().getId(),
                    request.dayOfWeek(),
                    request.startTime(),
                    request.endTime(),
                    slot.getId());
        }

        slot.setScheduleWindow(request.dayOfWeek(), request.startTime(), request.endTime());
        slot.setRoomLabel(request.roomLabel());
        TimetableSlot saved = timetableSlotRepository.saveAndFlush(slot);
        return TimetableSlotResponse.from(saved);
    }

    @Transactional
    public TimetableSlotResponse updateStatus(Long id, TimetableSlotStatusRequest request) {
        return updateStatus(id, request, null);
    }

    @Transactional
    public TimetableSlotResponse updateStatus(Long id, TimetableSlotStatusRequest request, UUID requesterUserId) {
        Objects.requireNonNull(request, "TimetableSlotStatusRequest is required");
        TimetableSlot slot = findSlotOrThrow(id);
        verifySlotOwnerIfCampus(slot, requesterUserId, "update status for this timetable slot");

        if (Boolean.TRUE.equals(request.active()) && !slot.isActive()) {
            if (!slot.getFacultyClass().isActive()) {
                throw new IllegalArgumentException("Cannot reactivate timetable slot for an inactive class");
            }
            validateNoFacultyTimeConflict(
                    slot.getFacultyClass().getFaculty().getId(),
                    slot.getFacultyClass().getId(),
                    slot.getDayOfWeek(),
                    slot.getStartTime(),
                    slot.getEndTime(),
                    slot.getId());
        }

        slot.setActive(request.active());
        TimetableSlot saved = timetableSlotRepository.saveAndFlush(slot);
        return TimetableSlotResponse.from(saved);
    }

    private Long resolveScopedFacultyId(Long facultyId, Long facultyClassId, UUID requesterUserId) {
        if (requesterUserId == null) {
            return facultyId;
        }
        Faculty caller = facultyRepository.findByUserIdWithDetails(requesterUserId)
                .filter(Faculty::isVerifiedActive)
                .orElseThrow(() -> new AccessDeniedException("Verified faculty access is required"));
        if (facultyClassId != null) {
            if (facultyClassId <= 0) {
                throw new IllegalArgumentException("Faculty class id must be a positive number");
            }
            FacultyClass fc = facultyClassRepository.findByIdWithDetails(facultyClassId)
                    .orElseThrow(() -> new ResourceNotFoundException("Faculty class not found with id: " + facultyClassId));
            if (!fc.getFaculty().getId().equals(caller.getId())) {
                throw new AccessDeniedException("You can only view timetable slots for your own classes");
            }
        }
        if (facultyId != null) {
            if (facultyId <= 0) {
                throw new IllegalArgumentException("Faculty id must be a positive number");
            }
            if (!caller.getId().equals(facultyId)) {
                throw new AccessDeniedException("You can only view your own timetable slots");
            }
        }
        return facultyId == null && facultyClassId == null ? caller.getId() : facultyId;
    }

    private static void verifySlotOwnerIfCampus(TimetableSlot slot, UUID requesterUserId, String actionDescription) {
        if (requesterUserId != null && !slot.getFacultyClass().getFaculty().getUser().getId().equals(requesterUserId)) {
            throw new AccessDeniedException("You can only " + actionDescription + " if you own the class");
        }
    }

    private void validateNoFacultyTimeConflict(
            Long facultyId,
            Long targetFacultyClassId,
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            Long excludeSlotId) {
        List<TimetableSlot> conflicts = timetableSlotRepository.findActiveConflictsForFaculty(
                facultyId, dayOfWeek, startTime, endTime);

        for (TimetableSlot conflict : conflicts) {
            if (excludeSlotId != null && conflict.getId().equals(excludeSlotId)) {
                continue;
            }
            throw buildConflictException(conflict, dayOfWeek, targetFacultyClassId);
        }
    }

    private DuplicateResourceException buildConflictException(
            TimetableSlot conflict,
            DayOfWeek dayOfWeek,
            Long targetFacultyClassId) {
        if (conflict.getFacultyClass().getId().equals(targetFacultyClassId)) {
            return new DuplicateResourceException(
                    "This class already has an active timetable slot on " + dayOfWeek
                            + " from " + conflict.getStartTime() + " to " + conflict.getEndTime());
        }
        return new DuplicateResourceException(
                "Faculty already has '" + conflict.getFacultyClass().getSubjectName() + "' scheduled on "
                        + dayOfWeek + " from " + conflict.getStartTime() + " to " + conflict.getEndTime());
    }

    private FacultyClass findActiveFacultyClass(Long facultyClassId) {
        if (facultyClassId == null || facultyClassId <= 0) {
            throw new IllegalArgumentException("Faculty class id must be a positive number");
        }
        FacultyClass facultyClass = facultyClassRepository.findByIdWithDetails(facultyClassId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Faculty class not found with id: " + facultyClassId));
        if (!facultyClass.isActive()) {
            throw new IllegalArgumentException("Cannot schedule timetable slot for an inactive class");
        }
        if (!facultyClass.getFaculty().isActive()) {
            throw new IllegalArgumentException("Cannot schedule timetable slot for an inactive faculty member");
        }
        return facultyClass;
    }

    private TimetableSlot findSlotOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Timetable slot id must be a positive number");
        }
        return timetableSlotRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Timetable slot not found with id: " + id));
    }

    private Student findActiveStudentByUserId(UUID userId) {
        Objects.requireNonNull(userId, "Student user id is required");
        Student student = studentRepository.findByUserIdWithDetails(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
        if (!student.isActive()) {
            throw new IllegalArgumentException("Student profile is not active");
        }
        return student;
    }
}
