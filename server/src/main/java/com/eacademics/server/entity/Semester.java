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
import java.time.LocalDate;
import java.util.Objects;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "semesters")
@DynamicUpdate
public class Semester {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false, updatable = false)
    private AcademicYear academicYear;

    @Column(name = "semester_number", nullable = false)
    private short semesterNumber;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private boolean active = true;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Semester() {
        // Required by JPA.
    }

    public Semester(
            AcademicYear academicYear,
            short semesterNumber,
            String name,
            LocalDate startDate,
            LocalDate endDate) {
        this.academicYear = Objects.requireNonNull(academicYear, "Academic year is required");
        updateDetails(semesterNumber, name, startDate, endDate);
    }

    public void updateDetails(short semesterNumber, String name, LocalDate startDate, LocalDate endDate) {
        if (semesterNumber < 1 || semesterNumber > 12) {
            throw new IllegalArgumentException("Semester number must be between 1 and 12");
        }
        String cleanName = normalizeName(name);
        Objects.requireNonNull(startDate, "Start date is required");
        Objects.requireNonNull(endDate, "End date is required");
        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("Semester end date must be after start date");
        }
        this.semesterNumber = semesterNumber;
        this.name = cleanName;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public AcademicYear getAcademicYear() {
        return academicYear;
    }

    public short getSemesterNumber() {
        return semesterNumber;
    }

    public String getName() {
        return name;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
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

    private static String normalizeName(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Semester name is required");
        }
        String trimmed = name.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Semester name cannot be blank");
        }
        if (trimmed.codePointCount(0, trimmed.length()) > 100) {
            throw new IllegalArgumentException("Semester name exceeds 100 characters");
        }
        return trimmed;
    }
}
