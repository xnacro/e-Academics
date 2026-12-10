package com.eacademics.server;

import static org.junit.jupiter.api.Assertions.*;

import com.eacademics.server.config.SecurityConfig;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

class GatewayCorsTests {

    private static UrlBasedCorsConfigurationSource corsSource(String allowedOrigin) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(allowedOrigin));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "X-CSRF-TOKEN", "Content-Type"));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    @Test
    void detectsCatalystGatewayAutomaticallyAndHonorsExplicitOverride() {
        assertFalse(SecurityConfig.isGatewayManagedCors("", ""));
        assertFalse(SecurityConfig.isGatewayManagedCors(null, null));
        assertTrue(SecurityConfig.isGatewayManagedCors("", "5000"));
        assertTrue(SecurityConfig.isGatewayManagedCors("true", ""));
        assertFalse(SecurityConfig.isGatewayManagedCors("false", "5000"));
    }

    @Test
    void gatewayManagedCorsSuppressesDuplicateHeadersWhileBlockingBadOrigins() throws Exception {
        CorsFilter filter = SecurityConfig.buildCorsFilter(corsSource("https://e-academics.onslate.in"), true);

        // Allowed simple/credentialed GET passes through without duplicate CORS headers.
        MockHttpServletRequest allowedGet = new MockHttpServletRequest("GET", "/api/auth/csrf");
        allowedGet.addHeader("Origin", "https://e-academics.onslate.in");
        MockHttpServletResponse allowedGetRes = new MockHttpServletResponse();
        MockFilterChain allowedGetChain = new MockFilterChain();
        filter.doFilter(allowedGet, allowedGetRes, allowedGetChain);

        assertNotNull(allowedGetChain.getRequest());
        assertEquals(200, allowedGetRes.getStatus());
        assertNull(allowedGetRes.getHeader("Access-Control-Allow-Origin"));
        assertNull(allowedGetRes.getHeader("Access-Control-Allow-Credentials"));

        // Allowed preflight passes validation without emitting duplicate headers.
        MockHttpServletRequest allowedOptions = new MockHttpServletRequest("OPTIONS", "/api/auth/token");
        allowedOptions.addHeader("Origin", "https://e-academics.onslate.in");
        allowedOptions.addHeader("Access-Control-Request-Method", "POST");
        allowedOptions.addHeader("Access-Control-Request-Headers", "X-CSRF-TOKEN");
        MockHttpServletResponse allowedOptionsRes = new MockHttpServletResponse();
        MockFilterChain allowedOptionsChain = new MockFilterChain();
        filter.doFilter(allowedOptions, allowedOptionsRes, allowedOptionsChain);

        assertNull(allowedOptionsChain.getRequest());
        assertEquals(200, allowedOptionsRes.getStatus());
        assertNull(allowedOptionsRes.getHeader("Access-Control-Allow-Origin"));

        // Unauthorized origin is still rejected by Spring with 403 before hitting controllers.
        MockHttpServletRequest badOriginGet = new MockHttpServletRequest("GET", "/api/auth/csrf");
        badOriginGet.addHeader("Origin", "https://evil.example.com");
        MockHttpServletResponse badOriginRes = new MockHttpServletResponse();
        MockFilterChain badOriginChain = new MockFilterChain();
        filter.doFilter(badOriginGet, badOriginRes, badOriginChain);

        assertNull(badOriginChain.getRequest());
        assertEquals(403, badOriginRes.getStatus());
    }

    @Test
    void localCorsModeStillEmitsStandardHeaders() throws Exception {
        CorsFilter filter = SecurityConfig.buildCorsFilter(corsSource("http://localhost:5173"), false);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/csrf");
        request.addHeader("Origin", "http://localhost:5173");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals("http://localhost:5173", response.getHeader("Access-Control-Allow-Origin"));
        assertEquals("true", response.getHeader("Access-Control-Allow-Credentials"));
    }
}
