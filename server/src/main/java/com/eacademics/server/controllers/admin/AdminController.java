package com.eacademics.server.controllers.admin;

import com.eacademics.server.dto.FacultyResponse;
import com.eacademics.server.dto.StudentResponse;
import com.eacademics.server.dto.admin.AccountStatusRequest;
import com.eacademics.server.dto.admin.AdminAuditLogResponse;
import com.eacademics.server.dto.admin.AdminCallerResponse;
import com.eacademics.server.dto.admin.AdminOverviewResponse;
import com.eacademics.server.dto.admin.AdminResponse;
import com.eacademics.server.dto.admin.AdminStatusRequest;
import com.eacademics.server.dto.admin.AdminUserSummaryResponse;
import com.eacademics.server.dto.admin.ChangeAdminPasswordRequest;
import com.eacademics.server.dto.admin.GrantAdminRequest;
import com.eacademics.server.dto.admin.ResetAdminPasswordRequest;
import com.eacademics.server.dto.admin.ToggleCrRequest;
import com.eacademics.server.dto.admin.VerifyFacultyRequest;
import com.eacademics.server.services.admin.AdminService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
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

/**
 * Governance endpoints for the isolated Admin Console (`/api/admin/**`).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/me")
    public AdminCallerResponse callerAccess(@AuthenticationPrincipal Jwt jwt) {
        return adminService.getCallerAccess(extractAdminId(jwt));
    }

    @PatchMapping("/me/password")
    public ResponseEntity<Void> changeOwnPassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangeAdminPasswordRequest request) {
        adminService.changeOwnPassword(extractAdminId(jwt), request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/overview")
    public AdminOverviewResponse overview() {
        return adminService.getOverview();
    }

    @GetMapping("/users")
    public List<AdminUserSummaryResponse> listUsers(
            @RequestParam(required = false) String query,
            @RequestParam(required = false, defaultValue = "ALL") String role) {
        return adminService.listUsers(query, role);
    }

    @PatchMapping("/users/{userId}/status")
    public AdminUserSummaryResponse updateAccountStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID userId,
            @Valid @RequestBody AccountStatusRequest request) {
        return adminService.updateAccountStatus(extractAdminId(jwt), userId, request);
    }

    @GetMapping("/admins")
    public List<AdminResponse> listAdmins(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean activeOnly) {
        return adminService.listAdmins(extractAdminId(jwt), activeOnly);
    }

    @PostMapping("/admins")
    public ResponseEntity<AdminResponse> grantAdmin(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody GrantAdminRequest request) {
        AdminResponse created = adminService.grantAdmin(extractAdminId(jwt), request);
        return ResponseEntity.created(URI.create("/api/admin/admins/" + created.id())).body(created);
    }

    @PatchMapping("/admins/{id}/status")
    public AdminResponse updateAdminStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody AdminStatusRequest request) {
        return adminService.updateAdminStatus(extractAdminId(jwt), id, request);
    }

    @PatchMapping("/admins/{id}/password")
    public AdminResponse resetAdminPassword(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ResetAdminPasswordRequest request) {
        return adminService.resetAdminPassword(extractAdminId(jwt), id, request);
    }

    @PatchMapping("/students/{studentId}/cr")
    public StudentResponse toggleStudentCr(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long studentId,
            @Valid @RequestBody ToggleCrRequest request) {
        return adminService.toggleStudentCr(extractAdminId(jwt), studentId, request);
    }

    @PatchMapping("/faculty/{facultyId}/verify")
    public FacultyResponse verifyFaculty(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long facultyId,
            @Valid @RequestBody VerifyFacultyRequest request) {
        return adminService.verifyFaculty(extractAdminId(jwt), facultyId, request);
    }

    @GetMapping("/audit-logs")
    public List<AdminAuditLogResponse> auditLogs(@RequestParam(defaultValue = "50") int limit) {
        return adminService.getAuditLogs(limit);
    }

    private static UUID extractAdminId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new IllegalArgumentException("Authenticated admin subject is required");
        }
        return UUID.fromString(jwt.getSubject());
    }
}
