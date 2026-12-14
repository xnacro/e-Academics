package com.eacademics.server.controllers;

import com.eacademics.server.config.SecurityConfig;
import com.eacademics.server.dto.CreateTimetableSlotRequest;
import com.eacademics.server.dto.TimetableSlotResponse;
import com.eacademics.server.dto.TimetableSlotStatusRequest;
import com.eacademics.server.dto.UpdateTimetableSlotRequest;
import com.eacademics.server.services.TimetableSlotService;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.DayOfWeek;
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
@RequestMapping("/api/timetable-slots")
public class TimetableSlotController {

    private final TimetableSlotService timetableSlotService;

    public TimetableSlotController(TimetableSlotService timetableSlotService) {
        this.timetableSlotService = timetableSlotService;
    }

    @PostMapping
    public ResponseEntity<TimetableSlotResponse> createSlot(
            @Valid @RequestBody CreateTimetableSlotRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        TimetableSlotResponse created = timetableSlotService.createSlot(
                request, SecurityConfig.extractCampusRequesterIfNotAdmin(jwt));
        return ResponseEntity.created(URI.create("/api/timetable-slots/" + created.id())).body(created);
    }

    @GetMapping
    public List<TimetableSlotResponse> listSlots(
            @RequestParam(required = false) Long facultyId,
            @RequestParam(required = false) Long facultyClassId,
            @RequestParam(required = false) DayOfWeek dayOfWeek,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @AuthenticationPrincipal Jwt jwt) {
        return timetableSlotService.getAll(
                facultyId, facultyClassId, dayOfWeek, activeOnly, SecurityConfig.extractCampusRequesterIfNotAdmin(jwt));
    }

    @GetMapping("/{id}")
    public TimetableSlotResponse getSlot(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return timetableSlotService.getById(id, SecurityConfig.extractCampusRequesterIfNotAdmin(jwt));
    }

    @PutMapping("/{id}")
    public TimetableSlotResponse updateSlot(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTimetableSlotRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return timetableSlotService.updateSlot(id, request, SecurityConfig.extractCampusRequesterIfNotAdmin(jwt));
    }

    @PatchMapping("/{id}/status")
    public TimetableSlotResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody TimetableSlotStatusRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return timetableSlotService.updateStatus(id, request, SecurityConfig.extractCampusRequesterIfNotAdmin(jwt));
    }

    @GetMapping("/for-student/{userId}")
    public List<TimetableSlotResponse> studentRoutine(
            @PathVariable UUID userId,
            @RequestParam(required = false) DayOfWeek dayOfWeek,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, userId);
        return timetableSlotService.getRoutineForStudent(userId, dayOfWeek);
    }
}
