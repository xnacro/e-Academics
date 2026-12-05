package com.eacademics.server.services;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Identity;
import com.eacademics.server.entity.Preferences;
import com.eacademics.server.entity.Profile;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.IdentityRepository;
import com.eacademics.server.repository.PreferencesRepository;
import com.eacademics.server.repository.ProfileRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final IdentityRepository identityRepository;
    private final ProfileRepository profileRepository;
    private final PreferencesRepository preferencesRepository;

    public AuthService(
            AccountRepository accountRepository,
            IdentityRepository identityRepository,
            ProfileRepository profileRepository,
            PreferencesRepository preferencesRepository) {
        this.accountRepository = accountRepository;
        this.identityRepository = identityRepository;
        this.profileRepository = profileRepository;
        this.preferencesRepository = preferencesRepository;
    }

    @Transactional
    public Account createAccount(String primaryEmail, String displayName) {
        Account account = accountRepository.save(new Account(primaryEmail, displayName));
        profileRepository.save(new Profile(account));
        preferencesRepository.save(new Preferences(account));
        return account;
    }

    /** Call with issuer and subject from a validated Google ID token. */
    @Transactional(readOnly = true)
    public Optional<Account> resolveReturningGoogleAccount(String issuer, String subject) {
        Optional<Account> existing = findGoogleAccount(issuer, subject);
        if (existing.isPresent() && existing.get().getAccountStatus() != Account.Status.ACTIVE) {
            throw new SecurityException("This account cannot sign in");
        }
        return existing;
    }

    private Optional<Account> findGoogleAccount(String issuer, String subject) {
        return identityRepository.findByIssuerAndProviderSubject(issuer, subject)
                .map(Identity::getAccount);
    }
}
