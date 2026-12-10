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
import java.util.Locale;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "admin", name = "audit_logs")
public class AdminAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private Account actor;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "target_type", nullable = false, length = 40)
    private String targetType;

    @Column(name = "target_id", nullable = false, length = 64)
    private String targetId;

    @Column(name = "summary", length = 300)
    private String summary;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected AdminAuditLog() {
    }

    public AdminAuditLog(
            Account actor,
            String action,
            String targetType,
            String targetId,
            String summary) {
        if (actor == null) {
            throw new IllegalArgumentException("Actor account is required for audit log");
        }
        this.actor = actor;
        this.action = normalizeRequiredUpper(action, 50, "Audit action");
        this.targetType = normalizeRequiredUpper(targetType, 40, "Audit target type");
        this.targetId = normalizeRequiredRaw(targetId, 64, "Audit target id");
        this.summary = normalizeSummary(summary);
    }

    public Long getId() {
        return id;
    }

    public Account getActor() {
        return actor;
    }

    public String getAction() {
        return action;
    }

    public String getTargetType() {
        return targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public String getSummary() {
        return summary;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static String normalizeRequiredUpper(String raw, int maxLen, String label) {
        String trimmed = normalizeRequiredRaw(raw, maxLen, label);
        return trimmed.toUpperCase(Locale.ROOT);
    }

    private static String normalizeRequiredRaw(String raw, int maxLen, String label) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        if (collapsed.length() > maxLen) {
            throw new IllegalArgumentException(label + " cannot exceed " + maxLen + " characters");
        }
        return collapsed;
    }

    private static String normalizeSummary(String raw) {
        if (raw == null) {
            return null;
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        if (collapsed.isEmpty()) {
            return null;
        }
        return collapsed.length() > 300 ? collapsed.substring(0, 300) : collapsed;
    }
}
