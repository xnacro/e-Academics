package com.eacademics.server.entity;

import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.StudentVerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "students")
@DynamicUpdate
public class Student {

    private static final Pattern ROLL_FORMAT = Pattern.compile("[A-Z0-9][A-Z0-9_-]{1,29}");
    private static final Pattern REGISTRATION_FORMAT = Pattern.compile("[A-Z0-9][A-Z0-9_-]{1,39}");
    private static final Pattern BATCH_FORMAT = Pattern.compile("[0-9]{4}-[0-9]{4}");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true, updatable = false)
    private Account user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;

    @Column(name = "roll_number", nullable = false, unique = true, length = 30)
    private String rollNumber;

    @Column(name = "registration_number", length = 40)
    private String registrationNumber;

    @Column(name = "batch_label", nullable = false, length = 20)
    private String batchLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private StudentVerificationStatus verificationStatus = StudentVerificationStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by_user_id")
    private Account verifiedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by_admin_id")
    private Admin verifiedByAdmin;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(nullable = false)
    private boolean cr = false;

    @Column(nullable = false)
    private boolean active = true;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Student() {
        // Required by JPA.
    }

    public Student(Account user, Department department, Semester semester, String rollNumber, String batchLabel) {
        this(user, department, semester, rollNumber, null, batchLabel);
    }

    public Student(
            Account user,
            Department department,
            Semester semester,
            String rollNumber,
            String registrationNumber,
            String batchLabel) {
        this.user = Objects.requireNonNull(user, "User account is required");
        this.department = Objects.requireNonNull(department, "Department is required");
        this.semester = Objects.requireNonNull(semester, "Semester is required");
        this.rollNumber = normalizeRollNumber(rollNumber);
        this.registrationNumber = normalizeRegistrationNumber(registrationNumber);
        this.batchLabel = normalizeBatchLabel(batchLabel);
    }

    public void updatePendingDetails(Department department, Semester semester, String rollNumber, String batchLabel) {
        updatePendingDetails(department, semester, rollNumber, this.registrationNumber, batchLabel);
    }

    public void updatePendingDetails(
            Department department,
            Semester semester,
            String rollNumber,
            String registrationNumber,
            String batchLabel) {
        if (this.verificationStatus == StudentVerificationStatus.VERIFIED) {
            throw new IllegalArgumentException(
                    "Verified student department, roll number, and registration number are permanently locked");
        }
        this.department = Objects.requireNonNull(department, "Department is required");
        this.semester = Objects.requireNonNull(semester, "Semester is required");
        this.rollNumber = normalizeRollNumber(rollNumber);
        this.registrationNumber = normalizeRegistrationNumber(registrationNumber);
        this.batchLabel = normalizeBatchLabel(batchLabel);
        if (this.verificationStatus == StudentVerificationStatus.REJECTED) {
            this.verificationStatus = StudentVerificationStatus.PENDING;
            this.verifiedBy = null;
            this.verifiedByAdmin = null;
            this.verifiedAt = null;
        }
    }

    public void verify(Account verifier, Instant verifiedAt) {
        if (this.verificationStatus == StudentVerificationStatus.VERIFIED) {
            throw new IllegalArgumentException("Student is already permanently verified");
        }
        this.verificationStatus = StudentVerificationStatus.VERIFIED;
        this.verifiedBy = Objects.requireNonNull(verifier, "Verifier account is required");
        this.verifiedByAdmin = null;
        this.verifiedAt = Objects.requireNonNull(verifiedAt, "Verification timestamp is required");
    }

    public void verifyByAdmin(Admin verifier, Instant verifiedAt) {
        if (this.verificationStatus == StudentVerificationStatus.VERIFIED) {
            throw new IllegalArgumentException("Student is already permanently verified");
        }
        this.verificationStatus = StudentVerificationStatus.VERIFIED;
        this.verifiedBy = null;
        this.verifiedByAdmin = Objects.requireNonNull(verifier, "Verifier admin is required");
        this.verifiedAt = Objects.requireNonNull(verifiedAt, "Verification timestamp is required");
    }

    public void reject(Account reviewer, Instant reviewedAt) {
        if (this.verificationStatus == StudentVerificationStatus.VERIFIED) {
            throw new IllegalArgumentException("Verified students cannot be rejected or unverified");
        }
        this.verificationStatus = StudentVerificationStatus.REJECTED;
        this.verifiedBy = Objects.requireNonNull(reviewer, "Reviewer account is required");
        this.verifiedByAdmin = null;
        this.verifiedAt = Objects.requireNonNull(reviewedAt, "Review timestamp is required");
    }

    public void rejectByAdmin(Admin reviewer, Instant reviewedAt) {
        if (this.verificationStatus == StudentVerificationStatus.VERIFIED) {
            throw new IllegalArgumentException("Verified students cannot be rejected or unverified");
        }
        this.verificationStatus = StudentVerificationStatus.REJECTED;
        this.verifiedBy = null;
        this.verifiedByAdmin = Objects.requireNonNull(reviewer, "Reviewer admin is required");
        this.verifiedAt = Objects.requireNonNull(reviewedAt, "Review timestamp is required");
    }

    public void promoteSemester(Semester nextSemester) {
        this.semester = Objects.requireNonNull(nextSemester, "Semester is required");
    }

    public void setCr(boolean cr) {
        this.cr = cr;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public Account getUser() {
        return user;
    }

    public Department getDepartment() {
        return department;
    }

    public Semester getSemester() {
        return semester;
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getBatchLabel() {
        return batchLabel;
    }

    public StudentVerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public Account getVerifiedBy() {
        return verifiedBy;
    }

    public Admin getVerifiedByAdmin() {
        return verifiedByAdmin;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public boolean isCr() {
        return cr;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public static String normalizeRollNumber(String rollNumber) {
        if (rollNumber == null) {
            throw new IllegalArgumentException("Roll number is required");
        }
        String normalized = rollNumber.strip().toUpperCase(Locale.ROOT);
        if (!ROLL_FORMAT.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Roll number must be 2-30 characters (A-Z, 0-9, _ or -) starting with a letter or digit");
        }
        return normalized;
    }

    public static String normalizeRegistrationNumber(String registrationNumber) {
        if (registrationNumber == null) {
            return null;
        }
        String trimmed = registrationNumber.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        String normalized = trimmed.toUpperCase(Locale.ROOT);
        if (!REGISTRATION_FORMAT.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Registration number must be 2-40 characters (A-Z, 0-9, _ or -) starting with a letter or digit");
        }
        return normalized;
    }

    private static String normalizeBatchLabel(String batchLabel) {
        if (batchLabel == null) {
            throw new IllegalArgumentException("Batch label is required (e.g. 2025-2029)");
        }
        String trimmed = batchLabel.strip();
        if (!BATCH_FORMAT.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Batch label must follow YYYY-YYYY format (e.g. 2025-2029)");
        }
        int startYear = Integer.parseInt(trimmed.substring(0, 4));
        int endYear = Integer.parseInt(trimmed.substring(5, 9));
        if (endYear <= startYear) {
            throw new IllegalArgumentException("Batch end year must be after start year");
        }
        return trimmed;
    }
}
