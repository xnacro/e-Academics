package com.eacademics.server.security;

import com.eacademics.server.config.SecurityConfig;
import com.eacademics.server.entity.Account;
import com.eacademics.server.services.AuthService;
import com.eacademics.server.services.JwtTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Instant;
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
    private static final String PENDING = GoogleLoginHandoff.class.getName();
    private record Pending(Instant deadline, AtomicReference<String> token) {}

    private final AuthService authService;
    private final JwtTokenService jwtTokens;
    private final String frontendOrigin;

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
        Account account;
        try {
            account = authService.signInWithGoogle(google.getIdToken().getIssuer().toString(),
                    google.getSubject(), google.getEmail(), Boolean.TRUE.equals(google.getEmailVerified()),
                    google.getFullName(), google.getPicture());
        } catch (SecurityException denied) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String token = jwtTokens.issueAccessToken(account);
        HttpSession session = request.getSession(true);
        session.setMaxInactiveInterval(60);
        session.setAttribute(PENDING, new Pending(Instant.now().plusSeconds(60), new AtomicReference<>(token)));
        response.sendRedirect(frontendOrigin + "/#google-complete");
    }

    public String consume(HttpSession session) {
        if (session == null || !(session.getAttribute(PENDING) instanceof Pending pending)
                || !Instant.now().isBefore(pending.deadline())) {
            return null;
        }
        return pending.token().getAndSet(null);
    }
}
