package com.eacademics.server.config;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Student;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    public static final String ISSUER = "e-academics";
    public static final String AUDIENCE = "e-academics-api";
    public static final String ADMIN_AUDIENCE = "e-academics-admin";

    @Bean
    SecretKey jwtKey(@Value("${JWT_SECRET_BASE64}") String encoded) {
        byte[] bytes = Base64.getDecoder().decode(encoded);
        if (bytes.length != 32) {
            throw new IllegalArgumentException("JWT_SECRET_BASE64 must encode 32 random bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> scopeValidator = jwt -> {
            List<String> aud = jwt.getAudience();
            if (aud == null) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Token audience is required", null));
            }
            String tokenType = jwt.getClaimAsString("token_type");
            if (aud.contains(ADMIN_AUDIENCE)) {
                if ("ADMIN".equals(tokenType) && !aud.contains(AUDIENCE)) {
                    return OAuth2TokenValidatorResult.success();
                }
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Invalid Admin token scope", null));
            }
            if (aud.contains(AUDIENCE) && (tokenType == null || "CAMPUS".equals(tokenType))) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Unrecognized token audience or scope", null));
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                scopeValidator,
                new JwtClaimValidator<>("exp", value -> value != null),
                new JwtClaimValidator<String>("sub", value -> value != null && !value.isBlank())));
        return decoder;
    }

    public static String cleanOrigin(String origin) {
        return origin == null ? "" : origin.strip().replaceAll("/+$", "");
    }

    @Bean
    Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter(
            AccountRepository accountRepository,
            AdminRepository adminRepository,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository) {
        return jwt -> {
            String tokenType = jwt.getClaimAsString("token_type");
            List<String> audience = jwt.getAudience();

            if ("ADMIN".equals(tokenType)) {
                if (audience == null || !audience.contains(ADMIN_AUDIENCE) || audience.contains(AUDIENCE)) {
                    throw new InvalidBearerTokenException("Invalid Admin token audience");
                }
                UUID adminId;
                try {
                    adminId = UUID.fromString(jwt.getSubject());
                } catch (IllegalArgumentException ex) {
                    throw new InvalidBearerTokenException("Invalid admin subject claim", ex);
                }
                Admin admin = adminRepository.findById(adminId)
                        .orElseThrow(() -> new InvalidBearerTokenException("Admin operator no longer exists"));
                if (!admin.isActive()) {
                    throw new InvalidBearerTokenException("Admin operator access has been revoked");
                }

                List<GrantedAuthority> authorities = new ArrayList<>();
                authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                if (admin.isSuperAdmin()) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
                }
                return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
            }

            if (audience != null && audience.contains(ADMIN_AUDIENCE)) {
                throw new InvalidBearerTokenException("Admin audience requires ADMIN token type");
            }

            UUID userId;
            try {
                userId = UUID.fromString(jwt.getSubject());
            } catch (IllegalArgumentException ex) {
                throw new InvalidBearerTokenException("Invalid account subject claim", ex);
            }

            Account account = accountRepository.findById(userId)
                    .orElseThrow(() -> new InvalidBearerTokenException("Account no longer exists"));
            if (account.getAccountStatus() != Account.Status.ACTIVE) {
                throw new InvalidBearerTokenException("Account is suspended or deactivated");
            }

            List<GrantedAuthority> authorities = new ArrayList<>();
            authorities.add(new SimpleGrantedAuthority("ROLE_USER"));

            if (facultyRepository.existsByUserIdAndActiveTrue(userId)) {
                authorities.add(new SimpleGrantedAuthority("ROLE_FACULTY"));
            }

            studentRepository.findByUserIdWithDetails(userId)
                    .filter(Student::isActive)
                    .ifPresent(student -> {
                        authorities.add(new SimpleGrantedAuthority("ROLE_STUDENT"));
                        if (student.getVerificationStatus() == StudentVerificationStatus.VERIFIED && student.isCr()) {
                            authorities.add(new SimpleGrantedAuthority("ROLE_CR"));
                        }
                    });

            return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
        };
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter,
            @Value("${AUTH_FRONTEND_ORIGIN:http://localhost:5173}") String frontendOrigin) throws Exception {
        var cors = new org.springframework.web.cors.CorsConfiguration();
        cors.setAllowedOrigins(List.of(cleanOrigin(frontendOrigin)));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        var source = new org.springframework.web.cors.UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return http.cors(config -> config.configurationSource(source))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/account/login", "/api/account/register").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/account/username-available").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/admin/auth/login").permitAll()
                        .requestMatchers("/api/admin/admins/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/account/**").hasRole("USER")
                        .requestMatchers(HttpMethod.POST,
                                "/api/departments/**",
                                "/api/academic-years/**",
                                "/api/semesters/**",
                                "/api/faculty/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/departments/**",
                                "/api/academic-years/**",
                                "/api/semesters/**",
                                "/api/faculty/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/departments/**",
                                "/api/academic-years/**",
                                "/api/semesters/**",
                                "/api/faculty/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/departments/**",
                                "/api/academic-years/**",
                                "/api/semesters/**",
                                "/api/faculty/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/students/*/verify").hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }
}
