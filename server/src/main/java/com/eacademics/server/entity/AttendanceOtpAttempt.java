package com.eacademics.server.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(schema = "academics", name = "attendance_otp_attempts")
public class AttendanceOtpAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private AttendanceSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "attempt_count", nullable = false)
    private short attemptCount;

    @Column(name = "last_attempt_at", nullable = false)
    private Instant lastAttemptAt;

    protected AttendanceOtpAttempt() {
    }

    public AttendanceOtpAttempt(AttendanceSession session, Student student, Instant now) {
        if (session == null) {
            throw new IllegalArgumentException("Attendance session is required");
        }
        if (student == null) {
            throw new IllegalArgumentException("Student is required");
        }
        this.session = session;
        this.student = student;
        this.attemptCount = 0;
        this.lastAttemptAt = now != null ? now : Instant.now();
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

    public short getAttemptCount() {
        return attemptCount;
    }

    public Instant getLastAttemptAt() {
        return lastAttemptAt;
    }

    public short incrementAttempt(Instant now) {
        if (attemptCount < Short.MAX_VALUE) {
            this.attemptCount++;
        }
        this.lastAttemptAt = now != null ? now : Instant.now();
        return this.attemptCount;
    }
}
