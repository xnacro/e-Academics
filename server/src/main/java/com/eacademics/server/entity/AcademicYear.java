package com.eacademics.server.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.regex.Pattern;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "academic_years")
@DynamicUpdate
public class AcademicYear {

    private static final Pattern LABEL_FORMAT = Pattern.compile("[0-9]{4}-[0-9]{4}");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String label;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "is_current", nullable = false)
    private boolean current = false;

    @Column(nullable = false)
    private boolean active = true;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected AcademicYear() {
        // Required by JPA.
    }

    public AcademicYear(String label, LocalDate startDate, LocalDate endDate) {
        updateDetails(label, startDate, endDate);
    }

    public void updateDetails(String label, LocalDate startDate, LocalDate endDate) {
        String normalizedLabel = normalizeLabel(label);
        Objects.requireNonNull(startDate, "Start date is required");
        Objects.requireNonNull(endDate, "End date is required");
        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("End date must be after start date");
        }
        this.label = normalizedLabel;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public void markCurrent(boolean current) {
        this.current = current;
        if (current) {
            this.active = true;
        }
    }

    public void setActive(boolean active) {
        this.active = active;
        if (!active) {
            this.current = false;
        }
    }

    public Long getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public boolean isCurrent() {
        return current;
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

    private static String normalizeLabel(String label) {
        if (label == null) {
            throw new IllegalArgumentException("Academic year label is required");
        }
        String trimmed = label.strip();
        if (!LABEL_FORMAT.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Academic year label must follow YYYY-YYYY format (e.g. 2026-2027)");
        }
        int startYear = Integer.parseInt(trimmed.substring(0, 4));
        int endYear = Integer.parseInt(trimmed.substring(5, 9));
        if (endYear <= startYear) {
            throw new IllegalArgumentException("Academic year end year must be after start year");
        }
        return trimmed;
    }
}
