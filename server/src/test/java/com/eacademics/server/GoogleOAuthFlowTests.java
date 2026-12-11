package com.eacademics.server;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.eacademics.server.security.GoogleLoginHandoff;
import jakarta.servlet.Filter;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@ActiveProfiles("google")
@TestPropertySource(properties = {
        "GOOGLE_CLIENT_ID=test-google-client-id",
        "GOOGLE_CLIENT_SECRET=test-google-client-secret",
        "JWT_SECRET_BASE64=ZWNhbXB1cy10ZXN0LWp3dC1zZWNyZXQta2V5LTMyYnk=",
        "spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.minimum-idle=1"
})
@Transactional
class GoogleOAuthFlowTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private GoogleLoginHandoff handoff;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    private MockMvc mockMvc;
    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    @Test
    void authorizationEndpointRedirectsToGoogleWithExpectedCallback() throws Exception {
        mockMvc.perform(get("http://localhost:5000/oauth2/authorization/google"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", containsString("https://accounts.google.com/o/oauth2/v2/auth")))
                .andExpect(header().string("Location", containsString("client_id=test-google-client-id")))
                .andExpect(header().string("Location",
                        containsString("redirect_uri=http://localhost:5000/login/oauth2/code/google")));

        mockMvc.perform(get("http://localhost:5000/login/oauth2/code/google?error=access_denied"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:5173"));
    }

    @Test
    void corsPreflightWorksForAuthAndAccountEndpoints() throws Exception {
        mockMvc.perform(options("http://localhost:5000/api/auth/token")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mockMvc.perform(options("http://localhost:5000/api/account/profile")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "PUT")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void googleHandoffExchangesOneTimeCodeWithoutCookiesForJwtAndProfile() throws Exception {
        String sub = "oauth-test-" + UUID.randomUUID();
        OidcIdToken idToken = new OidcIdToken(
                "raw-token",
                Instant.now(),
                Instant.now().plusSeconds(300),
                Map.of(
                        "iss", "https://accounts.google.com",
                        "sub", sub,
                        "email", sub + "@example.com",
                        "email_verified", true,
                        "name", "OAuth Tester",
                        "picture", "https://lh3.googleusercontent.com/test.png"));
        OidcUser oidcUser = new DefaultOidcUser(java.util.List.of(), idToken);

        var authRequest = new org.springframework.mock.web.MockHttpServletRequest("GET", "/login/oauth2/code/google");
        var authResponse = new org.springframework.mock.web.MockHttpServletResponse();
        handoff.onAuthenticationSuccess(authRequest, authResponse, new TestingAuthenticationToken(oidcUser, null));

        String redirectUrl = authResponse.getRedirectedUrl();
        assertNotNull(redirectUrl);
        String prefix = "http://localhost:5173/#google-complete=";
        assertTrue(redirectUrl.startsWith(prefix), "Unexpected redirect URL: " + redirectUrl);
        String code = redirectUrl.substring(prefix.length());
        assertFalse(code.isBlank());
        assertNull(authRequest.getSession(false));

        MvcResult tokenResult = mockMvc.perform(post("http://localhost:5000/api/auth/token")
                        .header("Origin", "http://localhost:5173")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andReturn();

        String accessToken = json.readTree(tokenResult.getResponse().getContentAsString()).get("accessToken").asText();
        assertFalse(accessToken.isBlank());

        // Second exchange with the same code must fail (one-time handoff).
        mockMvc.perform(post("http://localhost:5000/api/auth/token")
                        .header("Origin", "http://localhost:5173")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("http://localhost:5000/api/auth/token")
                        .header("Origin", "http://localhost:5173")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("code", "invalid-code"))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("http://localhost:5000/api/account/profile")
                        .header("Origin", "http://localhost:5173")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(sub + "@example.com"))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andExpect(jsonPath("$.onboardingComplete").value(false));
    }
}
