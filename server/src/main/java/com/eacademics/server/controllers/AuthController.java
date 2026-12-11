package com.eacademics.server.controllers;

import com.eacademics.server.security.GoogleLoginHandoff;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("google")
public class AuthController {
    public record TokenExchangeRequest(String code) {}
    public record TokenResponse(String accessToken, String tokenType) {}

    private final GoogleLoginHandoff handoff;

    public AuthController(GoogleLoginHandoff handoff) {
        this.handoff = handoff;
    }

    @PostMapping("/api/auth/token")
    public ResponseEntity<TokenResponse> exchange(@RequestBody(required = false) TokenExchangeRequest body) {
        String code = body == null ? null : body.code();
        String token = handoff.consume(code);
        if (token == null) {
            return ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new TokenResponse(token, "Bearer"));
    }
}
