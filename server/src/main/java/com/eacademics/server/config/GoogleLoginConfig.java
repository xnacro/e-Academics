package com.eacademics.server.config;

import com.eacademics.server.security.GoogleLoginHandoff;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@Profile("google")
public class GoogleLoginConfig {
    @Bean
    @Order(1)
    SecurityFilterChain googleLoginChain(HttpSecurity http, GoogleLoginHandoff handoff,
            @Value("${AUTH_FRONTEND_ORIGIN:http://localhost:5173}") String frontendOrigin) throws Exception {
        String allowedOrigin = SecurityConfig.cleanOrigin(frontendOrigin);
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(allowedOrigin));
        cors.setAllowedMethods(List.of("GET", "POST"));
        cors.setAllowedHeaders(List.of("X-CSRF-TOKEN", "Content-Type"));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/auth/**", cors);

        return http.securityMatcher("/oauth2/authorization/google", "/login/oauth2/code/google",
                        "/api/auth/csrf", "/api/auth/token")
                .cors(config -> config.configurationSource(source))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .requestCache(cache -> cache.disable())
                .oauth2Login(login -> login
                        .authorizedClientRepository(new HttpSessionOAuth2AuthorizedClientRepository())
                        .successHandler(handoff)
                        .failureHandler((request, response, failure) -> response.sendRedirect(allowedOrigin)))
                .build();
    }
}
