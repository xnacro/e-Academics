package com.eacademics.server.entity;

import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.ActorRole;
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
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "student_verification_logs")
public class StudentVerificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Column(nullable = false, length = 30, updatable = false)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20, updatable = false)
    private StudentVerificationStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 20, updatable = false)
    private StudentVerificationStatus toStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acted_by_user_id", updatable = false)
    private Account actedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acted_by_admin_id", updatable = false)
    private Admin actedByAdmin;

    @Column(name = "actor_name", nullable = false, length = 150, updatable = false)
    private String actorName;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", nullable = false, length = 30, updatable = false)
    private ActorRole actorRole;

    @Column(length = 300, updatable = false)
    private String remarks;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected StudentVerificationLog() {
        // Required by JPA.
    }

    public StudentVerificationLog(
            Student student,
            String action,
            StudentVerificationStatus fromStatus,
            StudentVerificationStatus toStatus,
            Account actedBy,
            String actorName,
            ActorRole actorRole,
            String remarks) {
        this.student = Objects.requireNonNull(student, "Student is required");
        this.action = requireNonBlank(action, 30, "Action");
        this.fromStatus = fromStatus;
        this.toStatus = Objects.requireNonNull(toStatus, "Target status is required");
        this.actedBy = Objects.requireNonNull(actedBy, "Actor account is required");
        this.actedByAdmin = null;
        this.actorName = requireNonBlank(actorName, 150, "Actor name");
        this.actorRole = Objects.requireNonNull(actorRole, "Actor role is required");
        this.remarks = cleanOptional(remarks, 300);
    }

    public StudentVerificationLog(
            Student student,
            String action,
            StudentVerificationStatus fromStatus,
            StudentVerificationStatus toStatus,
            Admin actedByAdmin,
            String actorName,
            ActorRole actorRole,
            String remarks) {
        this.student = Objects.requireNonNull(student, "Student is required");
        this.action = requireNonBlank(action, 30, "Action");
        this.fromStatus = fromStatus;
        this.toStatus = Objects.requireNonNull(toStatus, "Target status is required");
        this.actedBy = null;
        this.actedByAdmin = Objects.requireNonNull(actedByAdmin, "Actor admin is required");
        this.actorName = requireNonBlank(actorName, 150, "Actor name");
        this.actorRole = Objects.requireNonNull(actorRole, "Actor role is required");
        this.remarks = cleanOptional(remarks, 300);
    }

    public Long getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public String getAction() {
        return action;
    }

    public StudentVerificationStatus getFromStatus() {
        return fromStatus;
    }

    public StudentVerificationStatus getToStatus() {
        return toStatus;
    }

    public Account getActedBy() {
        return actedBy;
    }

    public Admin getActedByAdmin() {
        return actedByAdmin;
    }

    public String getActorName() {
        return actorName;
    }

    public ActorRole getActorRole() {
        return actorRole;
    }

    public String getRemarks() {
        return remarks;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static String requireNonBlank(String value, int maxLen, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(field + " cannot be blank");
        }
        if (trimmed.codePointCount(0, trimmed.length()) > maxLen) {
            throw new IllegalArgumentException(field + " exceeds " + maxLen + " characters");
        }
        return trimmed;
    }

    private static String cleanOptional(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.codePointCount(0, trimmed.length()) > maxLen) {
            throw new IllegalArgumentException("Remarks exceed " + maxLen + " characters");
        }
        return trimmed;
    }
}
