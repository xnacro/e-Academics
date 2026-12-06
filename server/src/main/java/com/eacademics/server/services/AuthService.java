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
        // A first login has no identity row to lock yet. Serialize callbacks for the same
        // Google subject until commit so the second callback sees the first one's insert.
        jdbc.query("select pg_advisory_xact_lock(hashtextextended(?, 0))",
                statement -> statement.setString(1, "google:" + subject), result -> { });

        Identity identity = identityRepository.findByIssuerAndProviderSubject(issuer, subject)
                .orElseGet(() -> {
                    Account account = provisionAccount(Account.fromGoogle(email, emailVerified, displayName), avatarUrl);
                    return new Identity(account, "google", issuer, subject);
                });
        Account account = identity.getAccount();
        requireActive(account);
        if (identity.getId() != null) {
            profileRepository.findById(account.getId())
                    .ifPresent(profile -> profile.updateAvatarFromProvider(avatarUrl));
        }
        Instant now = Instant.now();
        identity.recordAuthentication(now, email, emailVerified, displayName, avatarUrl);
        identityRepository.save(identity);
        account.recordLogin(now);
        return account;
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
