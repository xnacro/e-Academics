package com.eacademics.server.entity.admin;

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
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

/**
 * Isolated operator identity for the standalone Admin Console.
 */
@Entity
@Table(schema = "admin", name = "admins")
public class Admin {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "login_id", nullable = false, length = 150)
    private String loginId;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "password_hash", nullable = false, columnDefinition = "text")
    private String passwordHash;

    @Column(name = "super_admin", nullable = false)
    private boolean superAdmin;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private Admin assignedBy;

    @Column(name = "notes", length = 250)
    private String notes;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = { EventType.INSERT, EventType.UPDATE })
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Admin() {
    }

    public Admin(
            String loginId,
            String displayName,
            String passwordHash,
            boolean superAdmin,
            Admin assignedBy,
            String notes) {
        this.loginId = normalizeLoginId(loginId);
        this.displayName = normalizeDisplayName(displayName);
        this.passwordHash = normalizePasswordHash(passwordHash);
        this.superAdmin = superAdmin;
        this.assignedBy = assignedBy;
        this.notes = normalizeNotes(notes);
        this.active = true;
    }

    public UUID getId() {
        return id;
    }

    public String getLoginId() {
        return loginId;
    }

    public void setLoginId(String loginId) {
        this.loginId = normalizeLoginId(loginId);
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = normalizeDisplayName(displayName);
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = normalizePasswordHash(passwordHash);
    }

    public boolean isSuperAdmin() {
        return superAdmin;
    }

    public void setSuperAdmin(boolean superAdmin) {
        this.superAdmin = superAdmin;
    }

    public Admin getAssignedBy() {
        return assignedBy;
    }

    public void setAssignedBy(Admin assignedBy) {
        this.assignedBy = assignedBy;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = normalizeNotes(notes);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void markLoggedIn(Instant timestamp) {
        this.lastLoginAt = timestamp != null ? timestamp : Instant.now();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public static String normalizeLoginId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Admin login ID is required");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > 150) {
            throw new IllegalArgumentException("Admin login ID cannot exceed 150 characters");
        }
        return normalized;
    }

    private static String normalizeDisplayName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Admin display name is required");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 120) {
            throw new IllegalArgumentException("Admin display name cannot exceed 120 characters");
        }
        return trimmed;
    }

    private static String normalizePasswordHash(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Admin password hash is required");
        }
        return raw.trim();
    }

    private static String normalizeNotes(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 250) {
            throw new IllegalArgumentException("Admin notes cannot exceed 250 characters");
        }
        return trimmed;
    }
}
