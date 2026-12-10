package com.eacademics.server;

import static org.junit.jupiter.api.Assertions.*;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.services.JwtTokenService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class JwtTokenServiceTests {

    private static final SecretKey TEST_KEY = new SecretKeySpec(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8),
            "HmacSHA256");

    private static Jwt decode(String token) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(TEST_KEY)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        return decoder.decode(token);
    }

    @Test
    void defaultsCampusTokenToFifteenDaysAndAdminTokenToThirtyMinutes() {
        JwtTokenService service = new JwtTokenService(new NimbusJwtEncoder(new ImmutableSecret<>(TEST_KEY)));

        Account account = new Account("student@example.com", "Student User");
        ReflectionTestUtils.setField(account, "id", UUID.randomUUID());

        Jwt campusJwt = decode(service.issueAccessToken(account));
        assertEquals(Duration.ofDays(15), Duration.between(campusJwt.getIssuedAt(), campusJwt.getExpiresAt()));

        Admin admin = new Admin("admin@example.com", "Admin Operator", "hash", false, null, "system");
        ReflectionTestUtils.setField(admin, "id", UUID.randomUUID());

        Jwt adminJwt = decode(service.issueAdminToken(admin));
        assertEquals(Duration.ofMinutes(30), Duration.between(adminJwt.getIssuedAt(), adminJwt.getExpiresAt()));
        assertEquals(1800L, service.getAdminTokenLifetimeSeconds());
    }

    @Test
    void validatesPositiveCampusTokenLifetime() {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(TEST_KEY));
        assertThrows(IllegalArgumentException.class, () -> new JwtTokenService(encoder, Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new JwtTokenService(encoder, Duration.ofMinutes(-5)));
    }
}
