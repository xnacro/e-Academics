package com.eacademics.server.security;

import com.eacademics.server.config.SecurityConfig;
import com.eacademics.server.entity.Account;
import com.eacademics.server.services.AuthService;
import com.eacademics.server.services.JwtTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
@Profile("google")
public class GoogleLoginHandoff implements AuthenticationSuccessHandler {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration CODE_TTL = Duration.ofSeconds(60);
    private static final int MAX_PENDING = 10_000;
    private record Pending(Instant deadline, AtomicReference<String> token) {}

    private final AuthService authService;
    private final JwtTokenService jwtTokens;
    private final String frontendOrigin;
    private final ConcurrentHashMap<String, Pending> pendingCodes = new ConcurrentHashMap<>();

    public GoogleLoginHandoff(AuthService authService, JwtTokenService jwtTokens,
            @Value("${AUTH_FRONTEND_ORIGIN:http://localhost:5173}") String frontendOrigin) {
        this.authService = authService;
        this.jwtTokens = jwtTokens;
        this.frontendOrigin = SecurityConfig.cleanOrigin(frontendOrigin);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        OidcUser google = (OidcUser) authentication.getPrincipal();
        // Discard the provider tokens and the temporary OAuth security context.
        HttpSession oauthSession = request.getSession(false);
        if (oauthSession != null) {
            oauthSession.invalidate();
        }
        String token;
        try {
            Account account = authService.signInWithGoogle(google.getIdToken().getIssuer().toString(),
                    google.getSubject(), google.getEmail(), Boolean.TRUE.equals(google.getEmailVerified()),
                    google.getFullName(), google.getPicture());
            token = jwtTokens.issueAccessToken(account);
        } catch (SecurityException denied) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Instant now = Instant.now();
        pendingCodes.entrySet().removeIf(entry -> !now.isBefore(entry.getValue().deadline()));
        if (pendingCodes.size() >= MAX_PENDING) {
            pendingCodes.clear();
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        pendingCodes.put(code, new Pending(now.plus(CODE_TTL), new AtomicReference<>(token)));
        response.sendRedirect(frontendOrigin + "/#google-complete=" + code);
    }

    public String consume(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        Pending pending = pendingCodes.remove(code.strip());
        if (pending == null || !Instant.now().isBefore(pending.deadline())) {
            return null;
        }
        return pending.token().getAndSet(null);
    }
}
