package com.eacademics.server.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "users", name = "accounts")
@DynamicUpdate
public class Account {

    public enum Status {
        ACTIVE, SUSPENDED, DEACTIVATED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "primary_email", length = 320)
    private String primaryEmail;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(length = 30)
    private String username;

    @Column(name = "display_name", length = 150)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 20)
    private Status accountStatus = Status.ACTIVE;

    // PostgreSQL supplies both timestamps on insert and updates updated_at via a trigger.
    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "deactivated_at")
    private Instant deactivatedAt;

    protected Account() {
        // JPA uses this constructor when loading a row.
    }

    public Account(String primaryEmail, String displayName) {
        this.primaryEmail = primaryEmail;
        this.displayName = displayName;
    }

    public UUID getId() {
        return id;
    }

    public static Account fromGoogle(String email, boolean verified, String displayName) {
        Account account = new Account(email, displayName);
        account.emailVerified = email != null && verified;
        return account;
    }

    public void recordLogin(Instant time) {
        lastLoginAt = java.util.Objects.requireNonNull(time, "time");
    }

    public String getPrimaryEmail() {
        return primaryEmail;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void updateDisplayDetails(String displayName, String username) {
        this.displayName = displayName;
        this.username = username;
    }

    public void changeAccountStatus(Status nextStatus, Instant now) {
        Status validated = java.util.Objects.requireNonNull(nextStatus, "Account status is required");
        this.accountStatus = validated;
        if (validated == Status.DEACTIVATED) {
            this.deactivatedAt = now != null ? now : Instant.now();
        } else {
            this.deactivatedAt = null;
        }
    }

    public void markEmailVerified() {
        this.emailVerified = true;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Status getAccountStatus() {
        return accountStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public Instant getDeactivatedAt() {
        return deactivatedAt;
    }
}
