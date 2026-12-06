package com.eacademics.server.controllers;

import com.eacademics.server.services.AccountAccessService;
import com.eacademics.server.services.AccountAccessService.Details;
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
    public record Session(String accessToken) {}
    private final AccountAccessService service;

    public AccountAccessController(AccountAccessService service) { this.service = service; }

    private ResponseEntity<Session> session(String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Session(token));
    }

    @PostMapping("/register")
    public ResponseEntity<Session> register(@RequestBody Signup input) {
        return session(service.register(input.email(), input.password(), input.profile()));
    }

    @PostMapping("/login")
    public ResponseEntity<Session> login(@RequestBody Login input) {
        return session(service.login(input.email(), input.password()));
    }

    @GetMapping("/profile")
    public AccountAccessService.ProfileView profile(@AuthenticationPrincipal Jwt jwt) {
        return service.details(UUID.fromString(jwt.getSubject()));
    }

    @PutMapping("/profile")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@AuthenticationPrincipal Jwt jwt, @RequestBody Details details) {
        service.update(UUID.fromString(jwt.getSubject()), details);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public void conflict() {}
}
