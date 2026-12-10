package com.eacademics.server.services;

import com.eacademics.server.config.SecurityConfig;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.admin.Admin;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
    private static final Duration DEFAULT_CAMPUS_LIFETIME = Duration.ofDays(15);
    private static final Duration ADMIN_LIFETIME = Duration.ofMinutes(30);
    private final JwtEncoder encoder;
    private final Duration campusLifetime;

    @Autowired
    public JwtTokenService(
            JwtEncoder encoder,
            @Value("${app.auth.campus-token-ttl:15d}") Duration campusLifetime) {
        if (campusLifetime == null || campusLifetime.isZero() || campusLifetime.isNegative()) {
            throw new IllegalArgumentException("Campus token TTL must be positive");
        }
        this.encoder = encoder;
        this.campusLifetime = campusLifetime;
    }

    public JwtTokenService(JwtEncoder encoder) {
        this(encoder, DEFAULT_CAMPUS_LIFETIME);
    }

    // Called by the trusted login handler after account provisioning commits.
    public String issueAccessToken(Account account) {
        if (account.getAccountStatus() != Account.Status.ACTIVE) {
            throw new SecurityException("This account cannot sign in");
        }
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .audience(List.of(SecurityConfig.AUDIENCE))
                .subject(Objects.requireNonNull(account.getId(), "Persisted account required").toString())
                .claim("token_type", "CAMPUS")
                .issuedAt(now)
                .expiresAt(now.plus(campusLifetime))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    // Called exclusively after verifying standalone Admin Console credentials.
    public String issueAdminToken(Admin admin) {
        if (admin == null || !admin.isActive()) {
            throw new SecurityException("Admin account is not active");
        }
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .audience(List.of(SecurityConfig.ADMIN_AUDIENCE))
                .subject(Objects.requireNonNull(admin.getId(), "Persisted admin required").toString())
                .claim("token_type", "ADMIN")
                .claim("super_admin", admin.isSuperAdmin())
                .issuedAt(now)
                .expiresAt(now.plus(ADMIN_LIFETIME))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public long getAdminTokenLifetimeSeconds() {
        return ADMIN_LIFETIME.toSeconds();
    }
}
