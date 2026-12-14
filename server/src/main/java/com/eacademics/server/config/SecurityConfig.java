package com.eacademics.server.config;

import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.admin.AdminRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.DispatcherType;
import java.io.IOException;
import java.io.OutputStream;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.DefaultCorsProcessor;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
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

    public static boolean isGatewayManagedCors(String authGatewayCors, String catalystPort) {
        if (authGatewayCors != null && !authGatewayCors.isBlank()) {
            return Boolean.parseBoolean(authGatewayCors.strip());
        }
        return catalystPort != null && !catalystPort.isBlank();
    }

    public static boolean hasElevatedRole() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> "ROLE_ADMIN".equals(role) || "ROLE_FACULTY".equals(role));
    }

    public static void requireSelfOrElevated(Jwt jwt, UUID targetUserId) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new AccessDeniedException("Authentication required");
        }
        if (hasElevatedRole()) {
            return;
        }
        if (targetUserId == null || !UUID.fromString(jwt.getSubject()).equals(targetUserId)) {
            throw new AccessDeniedException("You can only access your own academic records");
        }
    }

    public static UUID extractCampusRequesterIfNotAdmin(Jwt jwt) {
        if (jwt == null || "ADMIN".equals(jwt.getClaimAsString("token_type")) || jwt.getSubject() == null) {
            return null;
        }
        return UUID.fromString(jwt.getSubject());
    }

    public static CorsFilter buildCorsFilter(CorsConfigurationSource source, boolean gatewayManagesCors) {
        CorsFilter filter = new CorsFilter(source);
        if (!gatewayManagesCors) {
            return filter;
        }
        // Edge proxy (Catalyst ZGS) appends Access-Control-Allow-* headers; keep Spring's
        // origin validation (403 on bad origins) while dropping Spring's duplicate headers.
        filter.setCorsProcessor(new DefaultCorsProcessor() {
            @Override
            protected boolean handleInternal(ServerHttpRequest request, ServerHttpResponse response,
                    CorsConfiguration config, boolean preFlightRequest) throws IOException {
                boolean[] rejected = {false};
                ServerHttpResponse sandbox = new ServerHttpResponse() {
                    private final HttpHeaders scratch = new HttpHeaders();

                    @Override
                    public HttpHeaders getHeaders() {
                        return scratch;
                    }

                    @Override
                    public OutputStream getBody() {
                        return OutputStream.nullOutputStream();
                    }

                    @Override
                    public void setStatusCode(HttpStatusCode status) {
                        rejected[0] = true;
                    }

                    @Override
                    public void flush() {}

                    @Override
                    public void close() {}
                };
                boolean allowed = super.handleInternal(request, sandbox, config, preFlightRequest);
                if (!allowed || rejected[0]) {
                    super.rejectRequest(response);
                    return false;
                }
                return true;
            }
        });
        return filter;
    }

    @Bean
    Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter(
            AccountRepository accountRepository,
            AdminRepository adminRepository) {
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

            AccountRepository.AccountAuthView authView = accountRepository.findAuthViewById(userId)
                    .orElseThrow(() -> new InvalidBearerTokenException("Account no longer exists"));
            if (authView.getAccountStatus() != Account.Status.ACTIVE) {
                throw new InvalidBearerTokenException("Account is suspended or deactivated");
            }

            List<GrantedAuthority> authorities = new ArrayList<>();
            authorities.add(new SimpleGrantedAuthority("ROLE_USER"));

            if (authView.isVerifiedFaculty()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_FACULTY"));
            }

            if (authView.isActiveStudent()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_STUDENT"));
                if (authView.isVerifiedCr()) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_CR"));
                }
            }

            return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
        };
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter,
            @Value("${AUTH_FRONTEND_ORIGIN:http://localhost:5173}") String frontendOrigin,
            @Value("${AUTH_GATEWAY_CORS:}") String authGatewayCors,
            @Value("${X_ZOHO_CATALYST_LISTEN_PORT:}") String catalystPort) throws Exception {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(cleanOrigin(frontendOrigin)));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        boolean gatewayManagesCors = isGatewayManagedCors(authGatewayCors, catalystPort);
        return http.addFilter(buildCorsFilter(source, gatewayManagesCors))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/account/login", "/api/account/register").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/account/username-available").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/admin/auth/login").permitAll()
                        .requestMatchers("/api/admin/admins/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/account/**").hasRole("USER")
                        .requestMatchers(HttpMethod.POST, "/api/faculty/request").hasRole("USER")
                        .requestMatchers(HttpMethod.PUT, "/api/faculty/request").hasRole("USER")
                        .requestMatchers(HttpMethod.DELETE, "/api/faculty/request").hasRole("USER")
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
                        .requestMatchers(HttpMethod.POST, "/api/students").hasRole("USER")
                        .requestMatchers(HttpMethod.GET, "/api/students", "/api/students/*/verification-logs")
                                .hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.PATCH, "/api/students/*/verify").hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.POST, "/api/faculty-classes/join").hasRole("USER")
                        .requestMatchers(HttpMethod.GET, "/api/faculty-classes/for-student/**")
                                .hasRole("USER")
                        .requestMatchers(HttpMethod.GET,
                                        "/api/faculty-classes",
                                        "/api/faculty-classes/**")
                                .hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.POST, "/api/faculty-classes/**", "/api/timetable-slots/**")
                                .hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.PUT, "/api/faculty-classes/**", "/api/timetable-slots/**")
                                .hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.PATCH, "/api/faculty-classes/**", "/api/timetable-slots/**")
                                .hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.GET, "/api/timetable-slots/for-student/**")
                                .hasRole("USER")
                        .requestMatchers(HttpMethod.GET,
                                        "/api/timetable-slots",
                                        "/api/timetable-slots/**")
                                .hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.POST, "/api/attendance-sessions/*/mark").hasRole("USER")
                        .requestMatchers(HttpMethod.POST, "/api/attendance-sessions/**")
                                .hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.PATCH, "/api/attendance-sessions/*/headcount")
                                .hasAnyRole("ADMIN", "FACULTY", "CR")
                        .requestMatchers(HttpMethod.PATCH, "/api/attendance-sessions/**")
                                .hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers(HttpMethod.GET,
                                "/api/attendance-sessions/for-student/**",
                                "/api/attendance-sessions/student-history/**",
                                "/api/attendance-sessions/student-summary/**",
                                "/api/attendance-sessions/student-calendar/**")
                                .hasRole("USER")
                        .requestMatchers(HttpMethod.GET,
                                "/api/attendance-sessions",
                                "/api/attendance-sessions/**").hasAnyRole("ADMIN", "FACULTY")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }
}
