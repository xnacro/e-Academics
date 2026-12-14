package com.eacademics.server.services;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Identity;
import com.eacademics.server.entity.Preferences;
import com.eacademics.server.entity.Profile;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.IdentityRepository;
import com.eacademics.server.repository.PreferencesRepository;
import com.eacademics.server.repository.ProfileRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final IdentityRepository identityRepository;
    private final ProfileRepository profileRepository;
    private final PreferencesRepository preferencesRepository;
    private final JdbcTemplate jdbc;

    public AuthService(
            AccountRepository accountRepository,
            IdentityRepository identityRepository,
            ProfileRepository profileRepository,
            PreferencesRepository preferencesRepository,
            JdbcTemplate jdbc) {
        this.accountRepository = accountRepository;
        this.identityRepository = identityRepository;
        this.profileRepository = profileRepository;
        this.preferencesRepository = preferencesRepository;
        this.jdbc = jdbc;
    }

    @Transactional
    public Account createAccount(String primaryEmail, String displayName) {
        return provisionAccount(new Account(primaryEmail, displayName), null);
    }

    private Account provisionAccount(Account newAccount, String initialAvatarUrl) {
        Account account = accountRepository.save(newAccount);
        Profile profile = new Profile(account);
        profile.updateAvatarFromProvider(initialAvatarUrl);
        profileRepository.save(profile);
        preferencesRepository.save(new Preferences(account));
        return account;
    }

    /** Called by the login adapter only after Google ID token validation. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Account signInWithGoogle(String issuer, String subject, String email, boolean emailVerified,
                                    String displayName, String avatarUrl) {
        String normalizedEmail = normalizeOptionalEmail(email);
        String safeDisplayName = normalizeProviderDisplayName(displayName);
        // Serialize callbacks for both the Google subject and normalized email until commit
        // so concurrent Google logins or email signups cannot race into duplicate accounts.
        jdbc.query("select pg_advisory_xact_lock(hashtextextended(?, 0))",
                statement -> statement.setString(1, "google:" + subject), result -> { });
        if (normalizedEmail != null) {
            jdbc.query("select pg_advisory_xact_lock(hashtextextended(?, 0))",
                    statement -> statement.setString(1, "email:" + normalizedEmail), result -> { });
        }

        Identity identity = identityRepository.findByIssuerAndProviderSubject(issuer, subject).orElse(null);
        Account account;
        if (identity != null) {
            account = identity.getAccount();
            requireActive(account);
            if (emailVerified) {
                account.markEmailVerified();
            }
            profileRepository.findById(account.getId())
                    .ifPresent(profile -> profile.updateAvatarFromProvider(avatarUrl));
        } else {
            Account existingByEmail = (emailVerified && normalizedEmail != null)
                    ? accountRepository.findFirstByPrimaryEmailIgnoreCaseOrderByCreatedAtAsc(normalizedEmail).orElse(null)
                    : null;
            if (existingByEmail != null) {
                account = existingByEmail;
                requireActive(account);
                account.markEmailVerified();
                if ((account.getDisplayName() == null || account.getDisplayName().isBlank())
                        && safeDisplayName != null) {
                    account.updateDisplayDetails(safeDisplayName, account.getUsername());
                }
                profileRepository.findById(account.getId())
                        .ifPresent(profile -> profile.updateAvatarFromProvider(avatarUrl));
            } else {
                account = provisionAccount(Account.fromGoogle(normalizedEmail, emailVerified, safeDisplayName), avatarUrl);
            }
            identity = new Identity(account, "google", issuer, subject);
        }

        Instant now = Instant.now();
        identity.recordAuthentication(now, normalizedEmail != null ? normalizedEmail : email,
                emailVerified, safeDisplayName, avatarUrl);
        identityRepository.save(identity);
        account.recordLogin(now);
        return account;
    }

    private static String normalizeOptionalEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.strip().toLowerCase(Locale.ROOT);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeProviderDisplayName(String displayName) {
        if (displayName == null) {
            return null;
        }
        String trimmed = displayName.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.codePointCount(0, trimmed.length()) > 150) {
            return trimmed.substring(0, trimmed.offsetByCodePoints(0, 150));
        }
        return trimmed;
    }

    /** Call with issuer and subject from a validated Google ID token. */
    @Transactional(readOnly = true)
    public Optional<Account> resolveReturningGoogleAccount(String issuer, String subject) {
        Optional<Account> existing = findGoogleAccount(issuer, subject);
        existing.ifPresent(this::requireActive);
        return existing;
    }

    private void requireActive(Account account) {
        if (account.getAccountStatus() != Account.Status.ACTIVE) {
            throw new SecurityException("This account cannot sign in");
        }
    }

    private Optional<Account> findGoogleAccount(String issuer, String subject) {
        return identityRepository.findByIssuerAndProviderSubject(issuer, subject)
                .map(Identity::getAccount);
    }
}
