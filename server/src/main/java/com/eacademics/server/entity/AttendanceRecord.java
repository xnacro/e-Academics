package com.eacademics.server.entity;

import com.eacademics.server.entity.admin.Admin;
import com.eacademics.server.enums.AttendanceStatus;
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
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "attendance_records")
public class AttendanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AttendanceSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 25)
    private AttendanceStatus status;

    @Column(name = "submitted_lat")
    private Double submittedLat;

    @Column(name = "submitted_lng")
    private Double submittedLng;

    @Column(name = "gps_accuracy_m")
    private Double gpsAccuracyMeters;

    @Column(name = "distance_from_campus_m")
    private Double distanceFromCampusMeters;

    @Column(name = "gps_verified", nullable = false)
    private boolean gpsVerified;

    @Column(name = "otp_verified", nullable = false)
    private boolean otpVerified;

    @Column(name = "otp_attempts", nullable = false)
    private short otpAttempts;

    @Column(name = "marked_at", nullable = false)
    private Instant markedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "overridden_by")
    private Account overriddenBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "overridden_by_admin_id")
    private Admin overriddenByAdmin;

    @Column(name = "override_reason", length = 250)
    private String overrideReason;

    @Generated(event = { EventType.INSERT, EventType.UPDATE })
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected AttendanceRecord() {
    }

    private AttendanceRecord(AttendanceSession session, Student student) {
        if (session == null) {
            throw new IllegalArgumentException("Attendance session is required");
        }
        if (student == null) {
            throw new IllegalArgumentException("Student is required");
        }
        this.session = session;
        this.student = student;
    }

    public static AttendanceRecord createVerifiedSubmission(
            AttendanceSession session,
            Student student,
            AttendanceStatus status,
            Double submittedLat,
            Double submittedLng,
            Double gpsAccuracyMeters,
            Double distanceFromCampusMeters,
            boolean gpsVerified,
            boolean otpVerified,
            short otpAttempts,
            Instant markedAt) {
        return createVerifiedSubmission(
                session,
                student,
                status,
                submittedLat,
                submittedLng,
                gpsAccuracyMeters,
                distanceFromCampusMeters,
                gpsVerified,
                otpVerified,
                otpAttempts,
                markedAt,
                null);
    }

    public static AttendanceRecord createVerifiedSubmission(
            AttendanceSession session,
            Student student,
            AttendanceStatus status,
            Double submittedLat,
            Double submittedLng,
            Double gpsAccuracyMeters,
            Double distanceFromCampusMeters,
            boolean gpsVerified,
            boolean otpVerified,
            short otpAttempts,
            Instant markedAt,
            String reviewNote) {
        if (status != AttendanceStatus.PRESENT && status != AttendanceStatus.PENDING_VERIFICATION) {
            throw new IllegalArgumentException(
                    "Self-marked attendance must result in PRESENT or PENDING_VERIFICATION");
        }
        if (otpAttempts < 0) {
            throw new IllegalArgumentException("OTP attempts cannot be negative");
        }
        AttendanceRecord record = new AttendanceRecord(session, student);
        record.status = status;
        record.submittedLat = submittedLat;
        record.submittedLng = submittedLng;
        record.gpsAccuracyMeters = gpsAccuracyMeters;
        record.distanceFromCampusMeters = distanceFromCampusMeters;
        record.gpsVerified = gpsVerified;
        record.otpVerified = otpVerified;
        record.otpAttempts = otpAttempts;
        record.markedAt = markedAt != null ? markedAt : Instant.now();
        record.overrideReason = normalizeReason(reviewNote);
        return record;
    }

    public static AttendanceRecord createByFacultyAction(
            AttendanceSession session,
            Student student,
            AttendanceStatus status,
            Account actor,
            String reason,
            Instant markedAt) {
        AttendanceRecord record = new AttendanceRecord(session, student);
        record.applyFacultyAction(status, actor, reason, markedAt);
        return record;
    }

    public static AttendanceRecord createByAdminAction(
            AttendanceSession session,
            Student student,
            AttendanceStatus status,
            Admin actor,
            String reason,
            Instant markedAt) {
        AttendanceRecord record = new AttendanceRecord(session, student);
        record.applyAdminAction(status, actor, reason, markedAt);
        return record;
    }

    public void applyFacultyAction(
            AttendanceStatus status,
            Account actor,
            String reason,
            Instant markedAt) {
        if (status == null) {
            throw new IllegalArgumentException("Attendance status is required");
        }
        if (actor == null) {
            throw new IllegalArgumentException("Actor account is required for faculty override");
        }
        String normalizedReason = normalizeReason(reason);
        if (normalizedReason == null) {
            throw new IllegalArgumentException("Override reason is required");
        }
        this.status = status;
        this.overriddenBy = actor;
        this.overriddenByAdmin = null;
        this.overrideReason = normalizedReason;
        this.markedAt = markedAt != null ? markedAt : Instant.now();
    }

    public void applyAdminAction(
            AttendanceStatus status,
            Admin actor,
            String reason,
            Instant markedAt) {
        if (status == null) {
            throw new IllegalArgumentException("Attendance status is required");
        }
        if (actor == null) {
            throw new IllegalArgumentException("Actor admin is required for override");
        }
        String normalizedReason = normalizeReason(reason);
        if (normalizedReason == null) {
            throw new IllegalArgumentException("Override reason is required");
        }
        this.status = status;
        this.overriddenBy = null;
        this.overriddenByAdmin = actor;
        this.overrideReason = normalizedReason;
        this.markedAt = markedAt != null ? markedAt : Instant.now();
    }

    public Long getId() {
        return id;
    }

    public AttendanceSession getSession() {
        return session;
    }

    public Student getStudent() {
        return student;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public Double getSubmittedLat() {
        return submittedLat;
    }

    public Double getSubmittedLng() {
        return submittedLng;
    }

    public Double getGpsAccuracyMeters() {
        return gpsAccuracyMeters;
    }

    public Double getDistanceFromCampusMeters() {
        return distanceFromCampusMeters;
    }

    public boolean isGpsVerified() {
        return gpsVerified;
    }

    public boolean isOtpVerified() {
        return otpVerified;
    }

    public short getOtpAttempts() {
        return otpAttempts;
    }

    public Instant getMarkedAt() {
        return markedAt;
    }

    public Account getOverriddenBy() {
        return overriddenBy;
    }

    public Admin getOverriddenByAdmin() {
        return overriddenByAdmin;
    }

    public String getOverrideReason() {
        return overrideReason;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    private static String normalizeReason(String raw) {
        if (raw == null) {
            return null;
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        if (collapsed.isEmpty()) {
            return null;
        }
        if (collapsed.length() > 250) {
            throw new IllegalArgumentException("Override reason cannot exceed 250 characters");
        }
        return collapsed;
    }
}
