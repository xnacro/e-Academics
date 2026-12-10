package com.eacademics.server;

import static org.junit.jupiter.api.Assertions.*;

import com.eacademics.server.entity.Account;
import com.eacademics.server.services.AccountAccessService;
import com.eacademics.server.services.AccountAccessService.AccountRequestException;
import com.eacademics.server.services.AccountAccessService.AuthResult;
import com.eacademics.server.services.AccountAccessService.Details;
import com.eacademics.server.services.AccountAccessService.ProfileView;
import com.eacademics.server.services.AuthService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "JWT_SECRET_BASE64=ZWNhbXB1cy10ZXN0LWp3dC1zZWNyZXQta2V5LTMyYnk="
})
@Transactional
class AccountOnboardingTests {

    @Autowired
    private AccountAccessService accountAccess;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    void emailRegistrationPersistsAccountProfileAndCredentials() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "Test." + suffix + "@Example.com";
        String handle = "student." + suffix;

        AuthResult created = accountAccess.register(
                email,
                "strong-password-123",
                new Details(
                        "  Prince Kumar  ",
                        handle,
                        "+91 98765 43210",
                        "Bakhtiyarpur College of Engineering",
                        "Computer Science & Engineering",
                        "B.Tech CSE '27"));

        assertNotNull(created.accessToken());
        Jwt jwt = jwtDecoder.decode(created.accessToken());
        UUID userId = UUID.fromString(jwt.getSubject());

        ProfileView profile = created.profile();
        assertEquals(email.toLowerCase(), profile.email());
        assertFalse(profile.emailVerified());
        assertEquals("Prince Kumar", profile.displayName());
        assertEquals(handle, profile.username());
        assertEquals("+919876543210", profile.phoneNumber());
        assertEquals("Bakhtiyarpur College of Engineering", profile.collegeName());
        assertEquals("Computer Science & Engineering", profile.branch());
        assertEquals("B.Tech CSE '27", profile.headline());
        assertTrue(profile.onboardingComplete());

        assertFalse(accountAccess.checkUsername(handle, null).available());
        assertTrue(accountAccess.checkUsername(handle, userId).available());

        AuthResult loggedIn = accountAccess.login(email, "strong-password-123");
        assertEquals(handle, loggedIn.profile().username());
        assertTrue(loggedIn.profile().onboardingComplete());
    }

    @Test
    void emailRegistrationRejectsMissingPhoneOrUsername() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "bad." + suffix + "@example.com";

        AccountRequestException noPhone = assertThrows(AccountRequestException.class, () ->
                accountAccess.register(email, "strong-password-123",
                        new Details("Prince", "user_" + suffix, "", null, null, null)));
        assertEquals(HttpStatus.BAD_REQUEST, noPhone.status());
        assertEquals("INVALID_PHONE", noPhone.code());

        AccountRequestException noHandle = assertThrows(AccountRequestException.class, () ->
                accountAccess.register(email, "strong-password-123",
                        new Details("Prince", "", "+919876543210", null, null, null)));
        assertEquals(HttpStatus.BAD_REQUEST, noHandle.status());
        assertEquals("INVALID_USERNAME", noHandle.code());
    }

    @Test
    void googleOnboardingRequiresPhoneAndUsernameBeforeComplete() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Account googleAccount = authService.signInWithGoogle(
                "https://accounts.google.com",
                "sub-" + suffix,
                "google." + suffix + "@example.com",
                true,
                "Google Student",
                "https://lh3.googleusercontent.com/avatar.png");

        ProfileView initial = accountAccess.details(googleAccount.getId());
        assertFalse(initial.onboardingComplete());
        assertTrue(initial.emailVerified());
        assertEquals("Google Student", initial.displayName());
        assertEquals("https://lh3.googleusercontent.com/avatar.png", initial.avatarUrl());

        ProfileView completed = accountAccess.update(
                googleAccount.getId(),
                new Details(
                        "Google Student",
                        "g_" + suffix,
                        "+919876501234",
                        "",
                        "Information Technology",
                        "Aspiring Engineer"));

        assertTrue(completed.onboardingComplete());
        assertEquals("g_" + suffix, completed.username());
        assertEquals("+919876501234", completed.phoneNumber());
        assertEquals("Information Technology", completed.branch());
        assertNull(completed.collegeName());
    }
}
