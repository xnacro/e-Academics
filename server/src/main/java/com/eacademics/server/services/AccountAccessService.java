package com.eacademics.server.services;

import com.eacademics.server.entity.Account;
import com.eacademics.server.repository.AccountRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountAccessService {
    public record Details(String displayName, String username) {}
    public record ProfileView(String email, String displayName, String username) {}
    private record Credential(UUID id, String hash) {}
    private final JdbcTemplate jdbc;
    private final AccountRepository accounts;
    private final AuthService auth;
    private final JwtTokenService tokens;
    private final Pbkdf2PasswordEncoder encoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private final String dummyHash = encoder.encode(UUID.randomUUID().toString());

    public AccountAccessService(JdbcTemplate jdbc, AccountRepository accounts, AuthService auth, JwtTokenService tokens) {
        this.jdbc = jdbc;
        this.accounts = accounts;
        this.auth = auth;
        this.tokens = tokens;
    }

    private String normalize(String email) {
        String value = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (value.length() > 320 || !value.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw invalid();
        return value;
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid account details");
    }

    @Transactional
    public String register(String email, String password, Details details) {
        String login = normalize(email);
        if (password == null || password.length() < 12 || password.length() > 128) throw invalid();
        Account account = auth.createAccount(login, null);
        apply(account, details);
        accounts.flush();
        jdbc.update("insert into users.password_credentials(user_id,login_email,password_hash) values (?,?,?)",
                account.getId(), login, encoder.encode(password));
        account.recordLogin(java.time.Instant.now());
        return tokens.issueAccessToken(account);
    }

    @Transactional
    public String login(String email, String password) {
        String login = normalize(email);
        if (password == null || password.length() > 128) throw invalid();
        var row = jdbc.query("select user_id,password_hash from users.password_credentials where login_email=?",
                (rs, n) -> new Credential(rs.getObject(1, UUID.class), rs.getString(2)), login).stream().findFirst();
        boolean matches = encoder.matches(password, row.map(Credential::hash).orElse(dummyHash));
        if (!matches || row.isEmpty()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Account account = active(row.get().id());
        account.recordLogin(java.time.Instant.now());
        return tokens.issueAccessToken(account);
    }

    private Account active(UUID id) {
        return accounts.findById(id).filter(a -> a.getAccountStatus() == Account.Status.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    @Transactional(readOnly = true)
    public ProfileView details(UUID id) {
        Account account = active(id);
        return new ProfileView(account.getPrimaryEmail(), account.getDisplayName(), account.getUsername());
    }

    @Transactional
    public void update(UUID id, Details details) {
        apply(active(id), details);
    }

    private void apply(Account account, Details details) {
        if (details == null || details.displayName() == null) throw invalid();
        String name = details.displayName().strip();
        String handle = details.username() == null ? "" : details.username().strip();
        if (name.isEmpty() || name.length() > 150 || (!handle.isEmpty() &&
                !handle.matches("[a-z0-9][a-z0-9._-]{2,29}"))) throw invalid();
        account.updateDisplayDetails(name, handle.isEmpty() ? null : handle);
    }
}
