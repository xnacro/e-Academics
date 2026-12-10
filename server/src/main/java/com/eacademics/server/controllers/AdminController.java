package com.eacademics.server.controllers;

import com.eacademics.server.dto.AccountStatusRequest;
import com.eacademics.server.dto.AdminAuditLogResponse;
import com.eacademics.server.dto.AdminOverviewResponse;
import com.eacademics.server.dto.AdminResponse;
import com.eacademics.server.dto.AdminStatusRequest;
import com.eacademics.server.dto.AdminUserSummaryResponse;
import com.eacademics.server.dto.CallerAccessResponse;
import com.eacademics.server.dto.GrantAdminRequest;
import com.eacademics.server.dto.StudentResponse;
import com.eacademics.server.dto.ToggleCrRequest;
import com.eacademics.server.services.AdminService;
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

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/me")
    public CallerAccessResponse callerAccess(@AuthenticationPrincipal Jwt jwt) {
        return adminService.getCallerAccess(extractUserId(jwt));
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
        return adminService.updateAccountStatus(extractUserId(jwt), userId, request);
    }

    @GetMapping("/admins")
    public List<AdminResponse> listAdmins(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return adminService.listAdmins(activeOnly);
    }

    @PostMapping("/admins")
    public ResponseEntity<AdminResponse> grantAdmin(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody GrantAdminRequest request) {
        AdminResponse created = adminService.grantAdmin(extractUserId(jwt), request);
        return ResponseEntity.created(URI.create("/api/admin/admins/" + created.id())).body(created);
    }

    @PatchMapping("/admins/{id}/status")
    public AdminResponse updateAdminStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody AdminStatusRequest request) {
        return adminService.updateAdminStatus(extractUserId(jwt), id, request);
    }

    @PatchMapping("/students/{studentId}/cr")
    public StudentResponse toggleStudentCr(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long studentId,
            @Valid @RequestBody ToggleCrRequest request) {
        return adminService.toggleStudentCr(extractUserId(jwt), studentId, request);
    }

    @GetMapping("/audit-logs")
    public List<AdminAuditLogResponse> auditLogs(@RequestParam(defaultValue = "50") int limit) {
        return adminService.getAuditLogs(limit);
    }

    private static UUID extractUserId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new IllegalArgumentException("Authenticated user subject is required");
        }
        return UUID.fromString(jwt.getSubject());
    }
}
