package com.eacademics.server.services;

import com.eacademics.server.dto.FacultyResponse;
import com.eacademics.server.dto.StudentResponse;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.Profile;
import com.eacademics.server.entity.Student;
import com.eacademics.server.enums.FacultyVerificationStatus;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.ProfileRepository;
import com.eacademics.server.repository.StudentRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountAccessService {
    private static final Pattern USERNAME_FORMAT = Pattern.compile("[a-z0-9][a-z0-9._-]{2,29}");
    private static final Pattern PHONE_FORMAT = Pattern.compile("\\+[1-9][0-9]{7,14}");
    private static final Pattern EMAIL_FORMAT = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

    public record Details(
            String displayName,
            String username,
            String phoneNumber,
            String collegeName,
            String branch,
            String headline,
            String bio,
            String location,
            String coverImageUrl) {
        public Details(
                String displayName,
                String username,
                String phoneNumber,
                String collegeName,
                String branch,
                String headline) {
            this(displayName, username, phoneNumber, collegeName, branch, headline, null, null, null);
        }
    }

    public record ProfileView(
            UUID userId,
            String email,
            boolean emailVerified,
            String displayName,
            String username,
            String phoneNumber,
            String avatarUrl,
            String collegeName,
            String branch,
            String headline,
            String bio,
            String location,
            String coverImageUrl,
            boolean onboardingComplete) {}

    public record CampusContext(
            ProfileView profile,
            FacultyResponse faculty,
            StudentResponse student) {}

    public record AuthResult(String accessToken, ProfileView profile) {}

    public record UsernameCheck(boolean valid, boolean available) {}

    public static final class AccountRequestException extends RuntimeException {
        private final HttpStatus status;
        private final String code;

        public AccountRequestException(HttpStatus status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }

        public HttpStatus status() {
            return status;
        }

        public String code() {
            return code;
        }
    }

    private record Credential(UUID id, String hash) {}
    private final JdbcTemplate jdbc;
    private final AccountRepository accounts;
    private final ProfileRepository profiles;
    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final AuthService auth;
    private final JwtTokenService tokens;
    private final Pbkdf2PasswordEncoder encoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private final String dummyHash = encoder.encode(UUID.randomUUID().toString());

    public AccountAccessService(
            JdbcTemplate jdbc,
            AccountRepository accounts,
            ProfileRepository profiles,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            AuthService auth,
            JwtTokenService tokens) {
        this.jdbc = jdbc;
        this.accounts = accounts;
        this.profiles = profiles;
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.auth = auth;
        this.tokens = tokens;
    }

    private String normalizeEmail(String email) {
        String value = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (value.length() > 320 || !EMAIL_FORMAT.matcher(value).matches()) {
            throw invalid("INVALID_EMAIL", "Enter a valid email address.");
        }
        return value;
    }

    private String normalizePhone(String phoneNumber) {
        String cleaned = phoneNumber == null ? "" : phoneNumber.replaceAll("[\\s()-]", "").strip();
        if (!PHONE_FORMAT.matcher(cleaned).matches()) {
            throw invalid("INVALID_PHONE", "Enter a valid mobile number with country code (e.g. +919876543210).");
        }
        return cleaned;
    }

    private String normalizeUsername(String username) {
        String handle = username == null ? "" : username.strip();
        if (!USERNAME_FORMAT.matcher(handle).matches()) {
            throw invalid("INVALID_USERNAME", "Username must be 3–30 lowercase letters, numbers, dots, underscores, or hyphens.");
        }
        return handle;
    }

    private String normalizeDisplayName(String displayName) {
        String name = displayName == null ? "" : displayName.strip();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 150) {
            throw invalid("INVALID_NAME", "Enter your full name (up to 150 characters).");
        }
        return name;
    }

    private AccountRequestException invalid(String code, String message) {
        return new AccountRequestException(HttpStatus.BAD_REQUEST, code, message);
    }

    @Transactional
    public AuthResult register(String email, String password, Details details) {
        String login = normalizeEmail(email);
        if (password == null || password.length() < 12 || password.length() > 128) {
            throw invalid("INVALID_PASSWORD", "Password must be between 12 and 128 characters.");
        }
        if (details == null) {
            throw invalid("INVALID_INPUT", "Complete your profile details before continuing.");
        }
        String name = normalizeDisplayName(details.displayName());
        String handle = normalizeUsername(details.username());
        String phone = normalizePhone(details.phoneNumber());

        jdbc.query("select pg_advisory_xact_lock(hashtextextended(?, 0))",
                statement -> statement.setString(1, "email:" + login), result -> { });

        Boolean emailExists = jdbc.queryForObject(
                "select exists(select 1 from users.password_credentials where login_email=?)",
                Boolean.class, login);
        if (Boolean.TRUE.equals(emailExists)) {
            throw new AccountRequestException(HttpStatus.CONFLICT, "EMAIL_IN_USE",
                    "An account with this email already exists.");
        }
        if (accounts.findFirstByPrimaryEmailIgnoreCaseOrderByCreatedAtAsc(login).isPresent()) {
            throw new AccountRequestException(HttpStatus.CONFLICT, "EMAIL_IN_USE",
                    "An account with this email already exists. Sign in with Google instead.");
        }
        if (accounts.existsByUsernameIgnoreCase(handle)) {
            throw new AccountRequestException(HttpStatus.CONFLICT, "USERNAME_IN_USE",
                    "That username is already taken.");
        }

        Account account = auth.createAccount(login, null);
        account.updateDisplayDetails(name, handle);
        Profile profile = profiles.findById(account.getId())
                .orElseGet(() -> profiles.save(new Profile(account)));
        profile.changePhoneNumber(phone);
        profile.updateCampusDetails(
                details.collegeName(),
                details.branch(),
                details.headline(),
                details.bio(),
                details.location(),
                details.coverImageUrl());

        accounts.flush();
        profiles.flush();
        jdbc.update("insert into users.password_credentials(user_id,login_email,password_hash) values (?,?,?)",
                account.getId(), login, encoder.encode(password));
        account.recordLogin(Instant.now());
        return new AuthResult(tokens.issueAccessToken(account), buildView(account, profile));
    }

    @Transactional
    public AuthResult login(String email, String password) {
        String login = normalizeEmail(email);
        if (password == null || password.length() > 128) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        var row = jdbc.query("select user_id,password_hash from users.password_credentials where login_email=?",
                (rs, n) -> new Credential(rs.getObject(1, UUID.class), rs.getString(2)), login).stream().findFirst();
        boolean matches = encoder.matches(password, row.map(Credential::hash).orElse(dummyHash));
        if (!matches || row.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        Account account = active(row.get().id());
        account.recordLogin(Instant.now());
        Profile profile = profiles.findById(account.getId()).orElse(null);
        return new AuthResult(tokens.issueAccessToken(account), buildView(account, profile));
    }

    private Account active(UUID id) {
        return accounts.findById(id).filter(a -> a.getAccountStatus() == Account.Status.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    @Transactional(readOnly = true)
    public ProfileView details(UUID id) {
        Account account = active(id);
        Profile profile = profiles.findById(id).orElse(null);
        return buildView(account, profile);
    }

    @Transactional(readOnly = true)
    public CampusContext campusContext(UUID id) {
        ProfileView profileView = details(id);
        FacultyResponse faculty = facultyRepository.findByUserIdWithDetails(id)
                .filter(Faculty::isActive)
                .map(FacultyResponse::from)
                .orElse(null);
        StudentResponse student = studentRepository.findByUserIdWithDetails(id)
                .filter(Student::isActive)
                .map(StudentResponse::from)
                .orElse(null);
        return new CampusContext(profileView, faculty, student);
    }

    @Transactional
    public ProfileView update(UUID id, Details details) {
        Account account = active(id);
        if (details == null) {
            throw invalid("INVALID_INPUT", "Complete your profile details before continuing.");
        }
        String name = normalizeDisplayName(details.displayName());
        String handle = normalizeUsername(details.username());
        String phone = normalizePhone(details.phoneNumber());
        if (accounts.existsByUsernameIgnoreCaseAndIdNot(handle, id)) {
            throw new AccountRequestException(HttpStatus.CONFLICT, "USERNAME_IN_USE",
                    "That username is already taken.");
        }
        account.updateDisplayDetails(name, handle);
        Profile profile = profiles.findById(id).orElseGet(() -> new Profile(account));
        String lockedBranch = resolveLockedBranchIfVerified(id);
        String targetCollege = details.collegeName();
        String targetBranch = details.branch();
        if (lockedBranch != null) {
            String currentCollege = profile.getCollegeName();
            if (isTextChanged(targetCollege, currentCollege)) {
                throw invalid("LOCKED_ACADEMIC_FIELD",
                        "College cannot be changed once your academic profile is verified.");
            }
            if (isTextChanged(targetBranch, profile.getBranch()) && isTextChanged(targetBranch, lockedBranch)) {
                throw invalid("LOCKED_ACADEMIC_FIELD",
                        "Branch cannot be changed once your academic profile is verified.");
            }
            targetCollege = currentCollege;
            targetBranch = lockedBranch;
        }
        profile.changePhoneNumber(phone);
        profile.updateCampusDetails(
                targetCollege,
                targetBranch,
                details.headline(),
                details.bio(),
                details.location(),
                details.coverImageUrl());
        profiles.save(profile);
        accounts.flush();
        profiles.flush();
        return buildView(account, profile);
    }

    private String resolveLockedBranchIfVerified(UUID userId) {
        String verifiedStudentBranch = studentRepository.findByUserIdWithDetails(userId)
                .filter(s -> s.isActive() && s.getVerificationStatus() == StudentVerificationStatus.VERIFIED)
                .map(s -> s.getDepartment().getName())
                .orElse(null);
        if (verifiedStudentBranch != null) {
            return verifiedStudentBranch;
        }
        return facultyRepository.findByUserIdWithDetails(userId)
                .filter(f -> f.isActive() && f.getVerificationStatus() == FacultyVerificationStatus.VERIFIED)
                .map(f -> f.getDepartment().getName())
                .orElse(null);
    }

    private static boolean isTextChanged(String candidate, String existing) {
        String left = candidate == null ? "" : candidate.strip();
        String right = existing == null ? "" : existing.strip();
        return !left.equalsIgnoreCase(right);
    }

    @Transactional(readOnly = true)
    public UsernameCheck checkUsername(String username, UUID currentUserId) {
        String handle = username == null ? "" : username.strip();
        if (!USERNAME_FORMAT.matcher(handle).matches()) {
            return new UsernameCheck(false, false);
        }
        boolean taken = currentUserId == null
                ? accounts.existsByUsernameIgnoreCase(handle)
                : accounts.existsByUsernameIgnoreCaseAndIdNot(handle, currentUserId);
        return new UsernameCheck(true, !taken);
    }

    private ProfileView buildView(Account account, Profile profile) {
        String phone = profile == null ? null : profile.getPhoneNumber();
        boolean complete = account.getDisplayName() != null && !account.getDisplayName().isBlank()
                && account.getUsername() != null && !account.getUsername().isBlank()
                && phone != null && !phone.isBlank();
        return new ProfileView(
                account.getId(),
                account.getPrimaryEmail(),
                account.isEmailVerified(),
                account.getDisplayName(),
                account.getUsername(),
                phone,
                profile == null ? null : profile.getAvatarUrl(),
                profile == null ? null : profile.getCollegeName(),
                profile == null ? null : profile.getBranch(),
                profile == null ? null : profile.getHeadline(),
                profile == null ? null : profile.getBio(),
                profile == null ? null : profile.getLocation(),
                profile == null ? null : profile.getCoverImageUrl(),
                complete);
    }
}
