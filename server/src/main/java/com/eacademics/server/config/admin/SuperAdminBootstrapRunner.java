package com.eacademics.server.config.admin;

import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.entity.admin.AdminAuditLog;
import com.eacademics.server.repository.admin.AdminAuditLogRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

// Synchronizes the single environment-configured Super Admin operator on application startup.
@Component
public class SuperAdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapRunner.class);

    private final AdminRepository adminRepository;
    private final AdminAuditLogRepository auditLogRepository;
    private final TransactionTemplate transactionTemplate;
    private final String bootstrapLoginId;
    private final String bootstrapPasswordHash;
    private final String bootstrapDisplayName;

    public SuperAdminBootstrapRunner(
            AdminRepository adminRepository,
            AdminAuditLogRepository auditLogRepository,
            TransactionTemplate transactionTemplate,
            @Value("${app.admin.bootstrap.email:}") String bootstrapLoginId,
            @Value("${app.admin.bootstrap.password-hash:}") String bootstrapPasswordHash,
            @Value("${app.admin.bootstrap.display-name:Super Admin}") String bootstrapDisplayName) {
        this.adminRepository = adminRepository;
        this.auditLogRepository = auditLogRepository;
        this.transactionTemplate = transactionTemplate;
        this.bootstrapLoginId = bootstrapLoginId;
        this.bootstrapPasswordHash = bootstrapPasswordHash;
        this.bootstrapDisplayName = bootstrapDisplayName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (bootstrapLoginId == null || bootstrapLoginId.isBlank()
                || bootstrapPasswordHash == null || bootstrapPasswordHash.isBlank()) {
            return;
        }
        String normalizedLoginId = Admin.normalizeLoginId(bootstrapLoginId);
        String normalizedHash = bootstrapPasswordHash.trim();
        if (!normalizedHash.matches("^[0-9a-fA-F]{64,}$")) {
            log.warn("Configured Super Admin hash does not appear PBKDF2 hex-encoded; skipping bootstrap sync");
            return;
        }
        String displayName = (bootstrapDisplayName == null || bootstrapDisplayName.isBlank())
                ? "Super Admin"
                : bootstrapDisplayName.trim();

        transactionTemplate.executeWithoutResult(
                status -> syncSuperAdmin(normalizedLoginId, displayName, normalizedHash));
    }

    private void syncSuperAdmin(String loginId, String displayName, String passwordHash) {
        Admin existingSuper = adminRepository.findFirstBySuperAdminTrueOrderByCreatedAtAsc().orElse(null);

        if (existingSuper != null) {
            boolean updated = false;
            if (!existingSuper.getLoginId().equals(loginId)) {
                existingSuper.setLoginId(loginId);
                updated = true;
            }
            if (!existingSuper.getDisplayName().equals(displayName)) {
                existingSuper.setDisplayName(displayName);
                updated = true;
            }
            if (!existingSuper.getPasswordHash().equals(passwordHash)) {
                existingSuper.setPasswordHash(passwordHash);
                updated = true;
            }
            if (!existingSuper.isActive()) {
                existingSuper.setActive(true);
                updated = true;
            }
            if (existingSuper.getNotes() != null) {
                existingSuper.setNotes(null);
                updated = true;
            }
            if (updated) {
                adminRepository.saveAndFlush(existingSuper);
                auditLogRepository.save(new AdminAuditLog(
                        existingSuper,
                        "SYNC_SUPER_ADMIN",
                        "ADMIN",
                        existingSuper.getId().toString(),
                        "Updated Super Admin credentials"));
                log.info("Updated Super Admin configuration ({})", loginId);
            }
            return;
        }

        if (adminRepository.existsByLoginIdIgnoreCase(loginId)) {
            log.warn("An admin operator already exists with login {}; cannot provision Super Admin", loginId);
            return;
        }

        Admin created = adminRepository.saveAndFlush(new Admin(
                loginId,
                displayName,
                passwordHash,
                true,
                null,
                null));
        auditLogRepository.save(new AdminAuditLog(
                created,
                "BOOTSTRAP_SUPER_ADMIN",
                "ADMIN",
                created.getId().toString(),
                "Configured Super Admin account"));
        log.info("Configured Super Admin account ({})", loginId);
    }
}
