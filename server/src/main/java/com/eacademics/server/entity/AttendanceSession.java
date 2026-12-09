package com.eacademics.server.entity;

import com.eacademics.server.enums.AttendanceSessionStatus;
import com.eacademics.server.enums.SessionType;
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
import java.time.LocalDate;
import java.time.LocalTime;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "attendance_sessions")
public class AttendanceSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_class_id", nullable = false)
    private FacultyClass facultyClass;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "timetable_slot_id")
    private TimetableSlot timetableSlot;

    @Column(name = "session_date", nullable = false)
    private LocalDate sessionDate;

    @Column(name = "scheduled_start", nullable = false)
    private LocalTime scheduledStart;

    @Column(name = "scheduled_end", nullable = false)
    private LocalTime scheduledEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_type", nullable = false, length = 15)
    private SessionType sessionType;

    @Column(name = "room_label", length = 50)
    private String roomLabel;

    @Column(name = "topic_covered", length = 250)
    private String topicCovered;

    @Column(name = "physical_headcount")
    private Integer physicalHeadcount;

    @Column(name = "otp_hash", nullable = false, length = 128)
    private String otpHash;

    @Column(name = "otp_expires_at", nullable = false)
    private Instant otpExpiresAt;

    @Column(name = "geofence_lat", nullable = false)
    private double geofenceLat;

    @Column(name = "geofence_lng", nullable = false)
    private double geofenceLng;

    @Column(name = "geofence_radius_m", nullable = false)
    private int geofenceRadiusMeters;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AttendanceSessionStatus status = AttendanceSessionStatus.OPEN;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = { EventType.INSERT, EventType.UPDATE })
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected AttendanceSession() {
    }

    public AttendanceSession(
            FacultyClass facultyClass,
            TimetableSlot timetableSlot,
            LocalDate sessionDate,
            LocalTime scheduledStart,
            LocalTime scheduledEnd,
            SessionType sessionType,
            String roomLabel,
            String topicCovered,
            Integer physicalHeadcount,
            String otpHash,
            Instant otpExpiresAt,
            double geofenceLat,
            double geofenceLng,
            int geofenceRadiusMeters) {
        if (facultyClass == null) {
            throw new IllegalArgumentException("Faculty class is required");
        }
        if (sessionDate == null) {
            throw new IllegalArgumentException("Session date is required");
        }
        if (scheduledStart == null || scheduledEnd == null || !scheduledEnd.isAfter(scheduledStart)) {
            throw new IllegalArgumentException("Scheduled end time must be after start time");
        }
        if (sessionType == null) {
            throw new IllegalArgumentException("Session type is required");
        }
        validateGeofence(geofenceLat, geofenceLng, geofenceRadiusMeters);

        this.facultyClass = facultyClass;
        this.timetableSlot = timetableSlot;
        this.sessionDate = sessionDate;
        this.scheduledStart = scheduledStart;
        this.scheduledEnd = scheduledEnd;
        this.sessionType = sessionType;
        this.roomLabel = TimetableSlot.normalizeRoomLabel(roomLabel);
        this.topicCovered = normalizeOptionalText(topicCovered, 250, "Topic covered");
        setPhysicalHeadcount(physicalHeadcount);
        applyOtp(otpHash, otpExpiresAt);
        this.geofenceLat = geofenceLat;
        this.geofenceLng = geofenceLng;
        this.geofenceRadiusMeters = geofenceRadiusMeters;
        this.status = AttendanceSessionStatus.OPEN;
    }

    public Long getId() {
        return id;
    }

    public FacultyClass getFacultyClass() {
        return facultyClass;
    }

    public TimetableSlot getTimetableSlot() {
        return timetableSlot;
    }

    public LocalDate getSessionDate() {
        return sessionDate;
    }

    public LocalTime getScheduledStart() {
        return scheduledStart;
    }

    public LocalTime getScheduledEnd() {
        return scheduledEnd;
    }

    public SessionType getSessionType() {
        return sessionType;
    }

    public String getRoomLabel() {
        return roomLabel;
    }

    public String getTopicCovered() {
        return topicCovered;
    }

    public void setTopicCovered(String topicCovered) {
        this.topicCovered = normalizeOptionalText(topicCovered, 250, "Topic covered");
    }

    public Integer getPhysicalHeadcount() {
        return physicalHeadcount;
    }

    public void setPhysicalHeadcount(Integer physicalHeadcount) {
        if (physicalHeadcount != null && physicalHeadcount < 0) {
            throw new IllegalArgumentException("Physical headcount cannot be negative");
        }
        this.physicalHeadcount = physicalHeadcount;
    }

    public String getOtpHash() {
        return otpHash;
    }

    public Instant getOtpExpiresAt() {
        return otpExpiresAt;
    }

    public void regenerateOtp(String newOtpHash, Instant newOtpExpiresAt) {
        if (status != AttendanceSessionStatus.OPEN) {
            throw new IllegalArgumentException("Cannot regenerate OTP for a closed or cancelled session");
        }
        applyOtp(newOtpHash, newOtpExpiresAt);
    }

    public double getGeofenceLat() {
        return geofenceLat;
    }

    public double getGeofenceLng() {
        return geofenceLng;
    }

    public int getGeofenceRadiusMeters() {
        return geofenceRadiusMeters;
    }

    public AttendanceSessionStatus getStatus() {
        return status;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public void close(Instant now) {
        if (status != AttendanceSessionStatus.OPEN) {
            throw new IllegalArgumentException("Only an OPEN attendance session can be closed");
        }
        this.status = AttendanceSessionStatus.CLOSED;
        this.closedAt = now != null ? now : Instant.now();
    }

    public void cancel(Instant now) {
        if (status != AttendanceSessionStatus.OPEN) {
            throw new IllegalArgumentException("Only an OPEN attendance session can be cancelled");
        }
        this.status = AttendanceSessionStatus.CANCELLED;
        this.closedAt = now != null ? now : Instant.now();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    private void applyOtp(String hash, Instant expiresAt) {
        if (hash == null || hash.isBlank() || hash.length() > 128) {
            throw new IllegalArgumentException("Valid OTP hash is required");
        }
        if (expiresAt == null) {
            throw new IllegalArgumentException("OTP expiry timestamp is required");
        }
        this.otpHash = hash;
        this.otpExpiresAt = expiresAt;
    }

    public static void validateGeofence(double lat, double lng, int radiusMeters) {
        if (!Double.isFinite(lat) || lat < -90.0 || lat > 90.0) {
            throw new IllegalArgumentException("Geofence latitude must be between -90 and 90 degrees");
        }
        if (!Double.isFinite(lng) || lng < -180.0 || lng > 180.0) {
            throw new IllegalArgumentException("Geofence longitude must be between -180 and 180 degrees");
        }
        if (radiusMeters <= 0) {
            throw new IllegalArgumentException("Geofence radius must be greater than 0 meters");
        }
    }

    private static String normalizeOptionalText(String raw, int maxLen, String label) {
        if (raw == null) {
            return null;
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        if (collapsed.isEmpty()) {
            return null;
        }
        if (collapsed.length() > maxLen) {
            throw new IllegalArgumentException(label + " cannot exceed " + maxLen + " characters");
        }
        return collapsed;
    }
}
