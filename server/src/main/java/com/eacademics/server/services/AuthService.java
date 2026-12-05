package com.eacademics.server.services;

import com.eacademics.server.repository.AccountRepository;
import org.springframework.stereotype.Service;
import com.eacademics.server.entity.Account;

@Service
public class AuthService {

    private final AccountRepository accountRepository;

    public AuthService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public Account createAccount(String primaryEmail, String displayName) {
    Account account = new Account(primaryEmail, displayName);

    return accountRepository.save(account);

    }
}