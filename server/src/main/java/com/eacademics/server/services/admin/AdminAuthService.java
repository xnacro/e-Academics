package com.eacademics.server.services.admin;

import com.eacademics.server.dto.admin.AdminAuthResponse;
import com.eacademics.server.dto.admin.AdminCallerResponse;
import com.eacademics.server.dto.admin.AdminLoginRequest;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.entity.admin.AdminAuditLog;
import com.eacademics.server.repository.admin.AdminAuditLogRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import com.eacademics.server.services.JwtTokenService;
import java.time.Instant;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authenticates standalone Admin Console operators with isolated Admin-scoped JWTs.
 */
@Service
@Transactional(readOnly = true)
public class AdminAuthService {

    private final AdminRepository adminRepository;
    private final AdminAuditLogRepository auditLogRepository;
    private final JwtTokenService jwtTokenService;
    private final Pbkdf2PasswordEncoder passwordEncoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private final String dummyHash = passwordEncoder.encode("admin-console-timing-guard-placeholder");

    public AdminAuthService(
            AdminRepository adminRepository,
            AdminAuditLogRepository auditLogRepository,
            JwtTokenService jwtTokenService) {
        this.adminRepository = adminRepository;
        this.auditLogRepository = auditLogRepository;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional
    public AdminAuthResponse login(AdminLoginRequest request) {
        Objects.requireNonNull(request, "AdminLoginRequest is required");
        String normalizedLoginId = Admin.normalizeLoginId(request.loginId());
        String rawPassword = request.password();
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new BadCredentialsException("Invalid admin login ID or password");
        }

        Admin admin = adminRepository.findByLoginIdIgnoreCase(normalizedLoginId).orElse(null);
        if (admin == null) {
            passwordEncoder.matches(rawPassword, dummyHash);
            throw new BadCredentialsException("Invalid admin login ID or password");
        }
        if (!passwordEncoder.matches(rawPassword, admin.getPasswordHash())) {
            throw new BadCredentialsException("Invalid admin login ID or password");
        }
        if (!admin.isActive()) {
            throw new AccessDeniedException("Administrator operator access has been revoked");
        }

        admin.markLoggedIn(Instant.now());
        Admin saved = adminRepository.saveAndFlush(admin);

        auditLogRepository.save(new AdminAuditLog(
                saved,
                "ADMIN_LOGIN",
                "ADMIN",
                saved.getId().toString(),
                "Signed in to e-Campus Admin"));

        String accessToken = jwtTokenService.issueAdminToken(saved);
        return new AdminAuthResponse(
                accessToken,
                "Bearer",
                jwtTokenService.getAdminTokenLifetimeSeconds(),
                AdminCallerResponse.from(saved));
    }
}
