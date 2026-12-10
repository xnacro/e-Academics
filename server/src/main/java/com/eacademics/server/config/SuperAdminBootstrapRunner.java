package com.eacademics.server.config;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Admin;
import com.eacademics.server.entity.AdminAuditLog;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.AdminAuditLogRepository;
import com.eacademics.server.repository.AdminRepository;
import com.eacademics.server.services.AuthService;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class SuperAdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapRunner.class);

    private final AccountRepository accountRepository;
    private final AdminRepository adminRepository;
    private final AdminAuditLogRepository auditLogRepository;
    private final AuthService authService;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final Pbkdf2PasswordEncoder passwordEncoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    private final String bootstrapEmail;
    private final String bootstrapPassword;

    public SuperAdminBootstrapRunner(
            AccountRepository accountRepository,
            AdminRepository adminRepository,
            AdminAuditLogRepository auditLogRepository,
            AuthService authService,
            JdbcTemplate jdbcTemplate,
            TransactionTemplate transactionTemplate,
            @Value("${app.admin.bootstrap.email:}") String bootstrapEmail,
            @Value("${app.admin.bootstrap.password:}") String bootstrapPassword) {
        this.accountRepository = accountRepository;
        this.adminRepository = adminRepository;
        this.auditLogRepository = auditLogRepository;
        this.authService = authService;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
        this.bootstrapEmail = bootstrapEmail;
        this.bootstrapPassword = bootstrapPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (bootstrapEmail == null || bootstrapEmail.isBlank()) {
            return;
        }
        String normalizedEmail = bootstrapEmail.trim().toLowerCase(Locale.ROOT);
        transactionTemplate.executeWithoutResult(status -> provisionIfNeeded(normalizedEmail));
    }

    private void provisionIfNeeded(String email) {
        Account account = accountRepository.findByPrimaryEmailIgnoreCase(email).orElse(null);

        if (account == null) {
            if (adminRepository.existsBySuperAdminTrueAndActiveTrue()) {
                return;
            }
            account = authService.createAccount(email, "Super Admin");
            account.markEmailVerified();
            accountRepository.flush();
            log.info("Created bootstrap account for {}", email);
        } else {
            if (account.getAccountStatus() != Account.Status.ACTIVE) {
                log.warn("Configured bootstrap account {} is not ACTIVE; skipping auto-promotion", email);
                return;
            }
            if (!account.isEmailVerified()) {
                account.markEmailVerified();
            }
        }

        ensurePasswordCredentialIfMissing(account, email);

        if (!adminRepository.existsByUserId(account.getId()) && !adminRepository.existsBySuperAdminTrueAndActiveTrue()) {
            Admin created = adminRepository.saveAndFlush(
                    new Admin(account, true, null, "Bootstrapped initial super admin"));
            auditLogRepository.save(new AdminAuditLog(
                    account,
                    "BOOTSTRAP_SUPER_ADMIN",
                    "ADMIN",
                    created.getId().toString(),
                    "Initial super admin provisioned from environment config"));
            log.info("Provisioned initial super admin role for {}", email);
        }
    }

    private void ensurePasswordCredentialIfMissing(Account account, String email) {
        if (bootstrapPassword == null || bootstrapPassword.isBlank()) {
            return;
        }
        if (bootstrapPassword.length() < 12 || bootstrapPassword.length() > 128) {
            log.warn("Configured bootstrap password must be 12-128 characters; skipping credential creation");
            return;
        }
        Boolean hasCredential = jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM users.password_credentials WHERE user_id = ? OR LOWER(login_email) = ?)",
                Boolean.class,
                account.getId(),
                email);
        if (Boolean.FALSE.equals(hasCredential)) {
            jdbcTemplate.update(
                    "INSERT INTO users.password_credentials(user_id, login_email, password_hash) VALUES (?, ?, ?)",
                    account.getId(),
                    email,
                    passwordEncoder.encode(bootstrapPassword));
            log.info("Added password login credential for configured super admin {}", email);
        }
    }
}
