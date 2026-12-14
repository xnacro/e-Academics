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
        "JWT_SECRET_BASE64=ZWNhbXB1cy10ZXN0LWp3dC1zZWNyZXQta2V5LTMyYnk=",
        "spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.minimum-idle=1"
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
        assertEquals(userId, profile.userId());
        assertEquals(email.toLowerCase(), profile.email());
        assertNull(accountAccess.campusContext(userId).faculty());
        assertNull(accountAccess.campusContext(userId).student());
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
                        "Aspiring Engineer",
                        "Building campus tools & ML models.",
                        "Jamui, Bihar",
                        "preset:cobalt"));

        assertTrue(completed.onboardingComplete());
        assertEquals("g_" + suffix, completed.username());
        assertEquals("+919876501234", completed.phoneNumber());
        assertEquals("Information Technology", completed.branch());
        assertNull(completed.collegeName());
        assertEquals("Building campus tools & ML models.", completed.bio());
        assertEquals("Jamui, Bihar", completed.location());
        assertEquals("preset:cobalt", completed.coverImageUrl());
    }

    @Test
    void googleSignInLinksToExistingEmailAccountAndVerifiesEmailAndAvatar() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "link." + suffix + "@example.com";
        String handle = "link_" + suffix;

        AuthResult registered = accountAccess.register(
                email,
                "strong-password-123",
                new Details(
                        "Existing Student",
                        handle,
                        "+919811122233",
                        "GEC Jamui",
                        "CSE (AI & ML)",
                        "Batch 2025"));
        UUID originalId = UUID.fromString(jwtDecoder.decode(registered.accessToken()).getSubject());
        assertFalse(registered.profile().emailVerified());
        assertNull(registered.profile().avatarUrl());

        Account linked = authService.signInWithGoogle(
                "https://accounts.google.com",
                "sub-link-" + suffix,
                "Link." + suffix + "@Example.com",
                true,
                "Google Display Name",
                "https://lh3.googleusercontent.com/linked-avatar.png");

        assertEquals(originalId, linked.getId());
        ProfileView afterGoogle = accountAccess.details(originalId);
        assertTrue(afterGoogle.emailVerified());
        assertEquals("https://lh3.googleusercontent.com/linked-avatar.png", afterGoogle.avatarUrl());
        assertEquals("Existing Student", afterGoogle.displayName());
        assertEquals(handle, afterGoogle.username());

        AuthResult passwordAgain = accountAccess.login(email, "strong-password-123");
        assertTrue(passwordAgain.profile().emailVerified());
        assertEquals("https://lh3.googleusercontent.com/linked-avatar.png", passwordAgain.profile().avatarUrl());
    }

    @Test
    void emailRegistrationRejectsEmailAlreadyUsedByGoogleAccount() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "gfirst." + suffix + "@example.com";

        authService.signInWithGoogle(
                "https://accounts.google.com",
                "sub-first-" + suffix,
                email,
                true,
                "Google First",
                "https://lh3.googleusercontent.com/first.png");

        AccountRequestException conflict = assertThrows(AccountRequestException.class, () ->
                accountAccess.register(
                        email,
                        "strong-password-123",
                        new Details("Second Try", "gfirst_" + suffix, "+919811122244", null, null, null)));
        assertEquals(HttpStatus.CONFLICT, conflict.status());
        assertEquals("EMAIL_IN_USE", conflict.code());
    }

    @Test
    void googleSignInTruncatesOverlongDisplayNameSafely() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String overlongName = "A".repeat(175);

        Account account = authService.signInWithGoogle(
                "https://accounts.google.com",
                "sub-long-" + suffix,
                "long." + suffix + "@example.com",
                true,
                overlongName,
                null);

        assertEquals(150, account.getDisplayName().length());
    }
}
