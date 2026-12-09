package com.eacademics.server.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "academics", name = "departments")
@DynamicUpdate
public class Department {

    private static final Pattern CODE_FORMAT = Pattern.compile("[A-Z0-9][A-Z0-9_-]{1,29}");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30, updatable = false)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Department() {
        // Required by JPA & HIbernate : Prince.
    }

    public Department(String code, String name, String description) {
        this.code = normalizeCode(code);
        updateDetails(name, description);
    }

    public void updateDetails(String name, String description) {
        setName(name);
        setDescription(description);
    }

    public void setName(String name) {
        this.name = normalizeName(name);
    }

    public void setDescription(String description) {
        this.description = cleanDescription(description);
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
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

    private static String normalizeCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("Department code is required");
        }
        String normalized = code.strip().toUpperCase(Locale.ROOT);
        if (!CODE_FORMAT.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Department code must be 2-30 characters (A-Z, 0-9, _ or -) starting with a letter or digit");
        }
        return normalized;
    }

    private static String normalizeName(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Department name is required");
        }
        String trimmed = name.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Department name cannot be blank");
        }
        if (trimmed.codePointCount(0, trimmed.length()) > 150) {
            throw new IllegalArgumentException("Department name exceeds 150 characters");
        }
        return trimmed;
    }

    private static String cleanDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.codePointCount(0, trimmed.length()) > 500) {
            throw new IllegalArgumentException("Department description exceeds 500 characters");
        }
        return trimmed;
    }
}