package com.eacademics.server.controllers;

import com.eacademics.server.services.AccountAccessService;
import com.eacademics.server.services.AccountAccessService.AccountRequestException;
import com.eacademics.server.services.AccountAccessService.AuthResult;
import com.eacademics.server.services.AccountAccessService.CampusContext;
import com.eacademics.server.services.AccountAccessService.Details;
import com.eacademics.server.services.AccountAccessService.ProfileView;
import com.eacademics.server.services.AccountAccessService.UsernameCheck;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/account")
public class AccountAccessController {
    public record Signup(String email, String password, Details profile) {}
    public record Login(String email, String password) {}
    public record Session(String accessToken, ProfileView profile) {}
    public record ErrorResponse(String code, String message) {}

    private final AccountAccessService service;

    public AccountAccessController(AccountAccessService service) {
        this.service = service;
    }

    private ResponseEntity<Session> session(AuthResult result) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new Session(result.accessToken(), result.profile()));
    }

    @PostMapping("/register")
    public ResponseEntity<Session> register(@RequestBody Signup input) {
        return session(service.register(input.email(), input.password(), input.profile()));
    }

    @PostMapping("/login")
    public ResponseEntity<Session> login(@RequestBody Login input) {
        return session(service.login(input.email(), input.password()));
    }

    @GetMapping("/username-available")
    public UsernameCheck usernameAvailable(
            @RequestParam String username,
            @AuthenticationPrincipal Jwt jwt) {
        UUID currentUserId = jwt == null ? null : UUID.fromString(jwt.getSubject());
        return service.checkUsername(username, currentUserId);
    }

    @GetMapping("/profile")
    public ProfileView profile(@AuthenticationPrincipal Jwt jwt) {
        return service.details(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/campus-context")
    public CampusContext campusContext(@AuthenticationPrincipal Jwt jwt) {
        return service.campusContext(UUID.fromString(jwt.getSubject()));
    }

    @PutMapping("/profile")
    public ProfileView update(@AuthenticationPrincipal Jwt jwt, @RequestBody Details details) {
        return service.update(UUID.fromString(jwt.getSubject()), details);
    }

    @ExceptionHandler(AccountRequestException.class)
    public ResponseEntity<ErrorResponse> handleAccountRequest(AccountRequestException ex) {
        return ResponseEntity.status(ex.status()).body(new ErrorResponse(ex.code(), ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(new ErrorResponse("INVALID_INPUT", ex.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> conflict(DataIntegrityViolationException ex) {
        String raw = ex.getMostSpecificCause() == null ? "" : ex.getMostSpecificCause().getMessage();
        String lower = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
        if (lower.contains("uq_accounts_username")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ErrorResponse("USERNAME_IN_USE", "That username is already taken."));
        }
        if (lower.contains("password_credentials")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ErrorResponse("EMAIL_IN_USE", "An account with this email already exists."));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("CONFLICT", "That email or username is already in use."));
    }
}
