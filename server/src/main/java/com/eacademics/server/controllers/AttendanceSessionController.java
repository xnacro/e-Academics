package com.eacademics.server.controllers;

import com.eacademics.server.config.SecurityConfig;
import com.eacademics.server.dto.AttendanceReconciliationResponse;
import com.eacademics.server.dto.AttendanceRecordResponse;
import com.eacademics.server.dto.AttendanceSessionResponse;
import com.eacademics.server.dto.CloseAttendanceSessionRequest;
import com.eacademics.server.dto.MarkAttendanceRequest;
import com.eacademics.server.dto.OverrideAttendanceRequest;
import com.eacademics.server.dto.RecordHeadcountRequest;
import com.eacademics.server.dto.RegenerateOtpRequest;
import com.eacademics.server.dto.SessionAttendanceSheetResponse;
import com.eacademics.server.dto.StartAttendanceSessionRequest;
import com.eacademics.server.dto.StudentAttendanceCalendarResponse;
import com.eacademics.server.dto.StudentSubjectAttendanceSummaryResponse;
import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.services.AttendanceSessionService;
import jakarta.validation.Valid;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/attendance-sessions")
public class AttendanceSessionController {

    private static final MediaType TEXT_CSV_UTF8 = MediaType.parseMediaType("text/csv; charset=UTF-8");

    private final AttendanceSessionService attendanceSessionService;

    public AttendanceSessionController(AttendanceSessionService attendanceSessionService) {
        this.attendanceSessionService = attendanceSessionService;
    }

    @PostMapping
    public ResponseEntity<AttendanceSessionResponse> startSession(
            @Valid @RequestBody StartAttendanceSessionRequest request) {
        AttendanceSessionResponse created = attendanceSessionService.startSession(request);
        return ResponseEntity.created(URI.create("/api/attendance-sessions/" + created.id())).body(created);
    }

    @GetMapping
    public List<AttendanceSessionResponse> listSessions(
            @RequestParam(required = false) Long facultyClassId,
            @RequestParam(required = false) Long facultyId,
            @RequestParam(required = false) AttendanceSessionStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return attendanceSessionService.getAllSessions(facultyClassId, facultyId, status, fromDate, toDate);
    }

    @GetMapping("/{id}")
    public AttendanceSessionResponse getSession(@PathVariable Long id) {
        return attendanceSessionService.getSession(id);
    }

    @PostMapping("/{id}/regenerate-otp")
    public AttendanceSessionResponse regenerateOtp(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RegenerateOtpRequest request) {
        return attendanceSessionService.regenerateOtp(id, request);
    }

    @PatchMapping("/{id}/headcount")
    public AttendanceSessionResponse recordHeadcount(
            @PathVariable Long id,
            @Valid @RequestBody RecordHeadcountRequest request) {
        return attendanceSessionService.recordHeadcount(id, request);
    }

    @PostMapping("/{id}/close")
    public AttendanceReconciliationResponse closeSession(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CloseAttendanceSessionRequest request) {
        return attendanceSessionService.closeSession(id, request);
    }

    @PostMapping("/{id}/cancel")
    public AttendanceSessionResponse cancelSession(@PathVariable Long id) {
        return attendanceSessionService.cancelSession(id);
    }

    @PostMapping("/{id}/mark")
    public ResponseEntity<AttendanceRecordResponse> markAttendance(
            @PathVariable Long id,
            @Valid @RequestBody MarkAttendanceRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, request.studentUserId());
        AttendanceRecordResponse record = attendanceSessionService.markAttendance(id, request);
        return ResponseEntity
                .created(URI.create("/api/attendance-sessions/" + id + "/records"))
                .body(record);
    }

    @PostMapping("/{id}/override")
    public AttendanceRecordResponse overrideAttendance(
            @PathVariable Long id,
            @Valid @RequestBody OverrideAttendanceRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID actorAdminId = extractAdminIdIfPresent(jwt);
        return attendanceSessionService.overrideAttendance(id, request, actorAdminId);
    }

    private static UUID extractAdminIdIfPresent(Jwt jwt) {
        if (jwt != null && "ADMIN".equals(jwt.getClaimAsString("token_type")) && jwt.getSubject() != null) {
            return UUID.fromString(jwt.getSubject());
        }
        return null;
    }

    @GetMapping("/{id}/records")
    public List<AttendanceRecordResponse> sessionRecords(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return attendanceSessionService.getSessionRecords(
                id, SecurityConfig.extractCampusRequesterIfNotAdmin(jwt));
    }

    @GetMapping("/{id}/sheet")
    public SessionAttendanceSheetResponse sessionSheet(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return attendanceSessionService.getSessionSheet(
                id, SecurityConfig.extractCampusRequesterIfNotAdmin(jwt));
    }

    @GetMapping("/{id}/reconciliation")
    public AttendanceReconciliationResponse reconciliation(@PathVariable Long id) {
        return attendanceSessionService.getReconciliation(id);
    }

    @GetMapping("/for-student/{userId}")
    public List<AttendanceSessionResponse> openForStudent(
            @PathVariable UUID userId,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, userId);
        return attendanceSessionService.getOpenSessionsForStudent(userId);
    }

    @GetMapping("/student-history/{userId}")
    public List<AttendanceRecordResponse> studentHistory(
            @PathVariable UUID userId,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, userId);
        return attendanceSessionService.getStudentHistory(userId);
    }

    @GetMapping("/student-summary/{userId}")
    public List<StudentSubjectAttendanceSummaryResponse> studentSummary(
            @PathVariable UUID userId,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, userId);
        return attendanceSessionService.getStudentSubjectSummaries(userId);
    }

    @GetMapping("/student-calendar/{userId}")
    public StudentAttendanceCalendarResponse studentCalendar(
            @PathVariable UUID userId,
            @RequestParam(required = false) Long facultyClassId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal Jwt jwt) {
        SecurityConfig.requireSelfOrElevated(jwt, userId);
        return attendanceSessionService.getStudentAttendanceCalendar(
                userId, facultyClassId, fromDate, toDate);
    }

    @GetMapping("/reports")
    public List<AttendanceRecordResponse> reports(
            @RequestParam(required = false) Long facultyClassId,
            @RequestParam(required = false) Long facultyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return attendanceSessionService.getReportRows(facultyClassId, facultyId, fromDate, toDate);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) Long facultyClassId,
            @RequestParam(required = false) Long facultyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        String csv = attendanceSessionService.exportAttendanceCsv(facultyClassId, facultyId, fromDate, toDate);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"attendance-report.csv\"")
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
