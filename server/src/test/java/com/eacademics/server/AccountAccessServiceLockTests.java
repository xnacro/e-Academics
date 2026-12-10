package com.eacademics.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eacademics.server.entity.AcademicYear;
import com.eacademics.server.entity.Account;
import com.eacademics.server.entity.Department;
import com.eacademics.server.entity.Faculty;
import com.eacademics.server.entity.Profile;
import com.eacademics.server.entity.Semester;
import com.eacademics.server.entity.Student;
import com.eacademics.server.enums.StudentVerificationStatus;
import com.eacademics.server.repository.AccountRepository;
import com.eacademics.server.repository.FacultyRepository;
import com.eacademics.server.repository.ProfileRepository;
import com.eacademics.server.repository.StudentRepository;
import com.eacademics.server.services.AccountAccessService;
import com.eacademics.server.services.AuthService;
import com.eacademics.server.services.JwtTokenService;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

class AccountAccessServiceLockTests {

    private static final String SAVED_COLLEGE = "Government Engineering College, Jamui";
    private static final String OFFICIAL_BRANCH = "Computer Science and Engineering (AI & ML)";

    private record Fixture(
            UUID userId,
            Account account,
            Profile profile,
            Department department,
            Semester semester,
            AccountRepository accounts,
            ProfileRepository profiles,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            AccountAccessService service) {}

    private static Fixture createFixture() {
        UUID userId = UUID.randomUUID();
        Account account = new Account("aarav@example.com", "Aarav Sharma");
        ReflectionTestUtils.setField(account, "id", userId);
        account.updateDisplayDetails("Aarav Sharma", "aarav.sharma");

        Profile profile = new Profile(account);
        profile.changePhoneNumber("+919876543210");
        profile.updateCampusDetails(SAVED_COLLEGE, OFFICIAL_BRANCH, "B.Tech Student", null, null, null);

        Department department = new Department("CSE_AI_ML", OFFICIAL_BRANCH, null);
        AcademicYear year = new AcademicYear("2025-2026", LocalDate.of(2025, 7, 1), LocalDate.of(2026, 6, 30));
        Semester semester = new Semester(year, (short) 3, "Semester 3", LocalDate.of(2025, 7, 1), LocalDate.of(2025, 12, 20));

        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AccountRepository accounts = mock(AccountRepository.class);
        ProfileRepository profiles = mock(ProfileRepository.class);
        FacultyRepository facultyRepository = mock(FacultyRepository.class);
        StudentRepository studentRepository = mock(StudentRepository.class);
        AuthService auth = mock(AuthService.class);
        JwtTokenService tokens = mock(JwtTokenService.class);

        when(accounts.findById(userId)).thenReturn(Optional.of(account));
        when(accounts.existsByUsernameIgnoreCaseAndIdNot(any(), any())).thenReturn(false);
        when(profiles.findById(userId)).thenReturn(Optional.of(profile));

        AccountAccessService service = new AccountAccessService(
                jdbc, accounts, profiles, facultyRepository, studentRepository, auth, tokens);

        return new Fixture(
                userId, account, profile, department, semester, accounts, profiles, facultyRepository, studentRepository, service);
    }

    @Test
    void pendingStudentCanUpdateCollegeAndBranch() {
        Fixture f = createFixture();
        Student pendingStudent = new Student(f.account(), f.department(), f.semester(), "25AIML01", "25105129001", "2025-2029");
        when(f.studentRepository().findByUserIdWithDetails(f.userId())).thenReturn(Optional.of(pendingStudent));
        when(f.facultyRepository().findByUserIdWithDetails(f.userId())).thenReturn(Optional.empty());

        AccountAccessService.ProfileView view = f.service().update(
                f.userId(),
                new AccountAccessService.Details(
                        "Aarav Sharma",
                        "aarav.sharma",
                        "+919876543210",
                        "Bakhtiyarpur College of Engineering",
                        "Civil Engineering",
                        "Updated branch"));

        assertEquals("Bakhtiyarpur College of Engineering", view.collegeName());
        assertEquals("Civil Engineering", view.branch());
        verify(f.profiles()).save(f.profile());
    }

    @Test
    void verifiedStudentCannotChangeCollegeOrBranch() {
        Fixture f = createFixture();
        Student verifiedStudent = new Student(f.account(), f.department(), f.semester(), "25AIML01", "25105129001", "2025-2029");
        ReflectionTestUtils.setField(verifiedStudent, "verificationStatus", StudentVerificationStatus.VERIFIED);
        when(f.studentRepository().findByUserIdWithDetails(f.userId())).thenReturn(Optional.of(verifiedStudent));

        AccountAccessService.AccountRequestException collegeEx = assertThrows(
                AccountAccessService.AccountRequestException.class,
                () -> f.service().update(
                        f.userId(),
                        new AccountAccessService.Details(
                                "Aarav Sharma",
                                "aarav.sharma",
                                "+919876543210",
                                "Muzaffarpur Institute of Technology",
                                OFFICIAL_BRANCH,
                                "Headline")));
        assertEquals(HttpStatus.BAD_REQUEST, collegeEx.status());
        assertEquals("LOCKED_ACADEMIC_FIELD", collegeEx.code());

        AccountAccessService.AccountRequestException branchEx = assertThrows(
                AccountAccessService.AccountRequestException.class,
                () -> f.service().update(
                        f.userId(),
                        new AccountAccessService.Details(
                                "Aarav Sharma",
                                "aarav.sharma",
                                "+919876543210",
                                SAVED_COLLEGE,
                                "Mechanical Engineering",
                                "Headline")));
        assertEquals(HttpStatus.BAD_REQUEST, branchEx.status());
        assertEquals("LOCKED_ACADEMIC_FIELD", branchEx.code());

        verify(f.profiles(), never()).save(any());
    }

    @Test
    void verifiedStudentCanUpdateSocialProfileFieldsWithoutChangingCollegeOrBranch() {
        Fixture f = createFixture();
        Student verifiedStudent = new Student(f.account(), f.department(), f.semester(), "25AIML01", "25105129001", "2025-2029");
        ReflectionTestUtils.setField(verifiedStudent, "verificationStatus", StudentVerificationStatus.VERIFIED);
        when(f.studentRepository().findByUserIdWithDetails(f.userId())).thenReturn(Optional.of(verifiedStudent));

        AccountAccessService.ProfileView view = f.service().update(
                f.userId(),
                new AccountAccessService.Details(
                        "Aarav K. Sharma",
                        "aarav_k",
                        "+919876543210",
                        SAVED_COLLEGE,
                        OFFICIAL_BRANCH,
                        "B.Tech CSE (AI & ML) '29",
                        "Exploring Spring Boot & Distributed Systems",
                        "Jamui, Bihar",
                        "preset:campus-sunburst"));

        assertEquals("Aarav K. Sharma", view.displayName());
        assertEquals("aarav_k", view.username());
        assertEquals(SAVED_COLLEGE, view.collegeName());
        assertEquals(OFFICIAL_BRANCH, view.branch());
        assertEquals("B.Tech CSE (AI & ML) '29", view.headline());
        assertEquals("Exploring Spring Boot & Distributed Systems", view.bio());
        assertEquals("Jamui, Bihar", view.location());
        assertEquals("preset:campus-sunburst", view.coverImageUrl());
        verify(f.profiles()).save(f.profile());
    }

    @Test
    void verifiedFacultyCannotChangeCollegeOrBranch() {
        Fixture f = createFixture();
        Faculty verifiedFaculty = new Faculty(
                f.account(), f.department(), "FAC-01", "Assistant Professor", (Account) null);
        when(f.studentRepository().findByUserIdWithDetails(f.userId())).thenReturn(Optional.empty());
        when(f.facultyRepository().findByUserIdWithDetails(f.userId())).thenReturn(Optional.of(verifiedFaculty));

        AccountAccessService.AccountRequestException ex = assertThrows(
                AccountAccessService.AccountRequestException.class,
                () -> f.service().update(
                        f.userId(),
                        new AccountAccessService.Details(
                                "Aarav Sharma",
                                "aarav.sharma",
                                "+919876543210",
                                SAVED_COLLEGE,
                                "Electrical Engineering",
                                "Faculty Member")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.status());
        assertEquals("LOCKED_ACADEMIC_FIELD", ex.code());
        verify(f.profiles(), never()).save(any());
    }
}
