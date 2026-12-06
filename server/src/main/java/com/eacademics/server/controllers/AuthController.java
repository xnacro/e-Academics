package com.eacademics.server.controllers;

import com.eacademics.server.security.GoogleLoginHandoff;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("google")
public class AuthController {
    public record CsrfResponse(String headerName, String token) {}
    public record TokenResponse(String accessToken, String tokenType) {}

    private final GoogleLoginHandoff handoff;

    public AuthController(GoogleLoginHandoff handoff) {
        this.handoff = handoff;
    }

    @GetMapping("/api/auth/csrf")
    public ResponseEntity<CsrfResponse> csrf(CsrfToken csrf) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CsrfResponse(csrf.getHeaderName(), csrf.getToken()));
    }

    @PostMapping("/api/auth/token")
    public ResponseEntity<TokenResponse> exchange(HttpServletRequest request) {
        String token = handoff.consume(request.getSession(false));
        if (token == null) {
            return ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new TokenResponse(token, "Bearer"));
    }
}
