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
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

@Entity
@Table(schema = "users", name = "identities", uniqueConstraints = @UniqueConstraint(
        name = "uq_identity_issuer_subject", columnNames = {"issuer", "provider_subject"}))
@DynamicUpdate
public class Identity {

    private static final Pattern PROVIDER_SLUG = Pattern.compile("[a-z][a-z0-9_-]{0,29}");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private Account account;

    @Column(nullable = false, length = 30, updatable = false)
    private String provider;

    @Column(nullable = false, length = 512, updatable = false)
    private String issuer;

    @Column(name = "provider_subject", nullable = false, length = 255, updatable = false)
    private String providerSubject;

    @Column(name = "provider_email", length = 320)
    private String providerEmail;

    @Column(name = "provider_email_verified", nullable = false)
    private boolean providerEmailVerified;

    @Column(name = "provider_display_name", length = 150)
    private String providerDisplayName;

    @Column(name = "provider_avatar_url", columnDefinition = "text")
    private String providerAvatarUrl;

    // PostgreSQL supplies the empty object. Login updates preserve existing metadata.
    @JdbcTypeCode(SqlTypes.JSON)
    @Generated(event = EventType.INSERT)
    @Column(name = "provider_metadata", columnDefinition = "jsonb", nullable = false,
            insertable = false, updatable = false)
    private String providerMetadata;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    @Column(name = "last_authenticated_at")
    private Instant lastAuthenticatedAt;

    protected Identity() {
        // Required by JPA.
    }

    public Identity(Account account, String provider, String issuer, String providerSubject) {
        this.account = Objects.requireNonNull(account, "account");
        if (provider == null || !PROVIDER_SLUG.matcher(provider).matches()) {
            throw new IllegalArgumentException("Invalid identity provider slug");
        }
        this.provider = provider;
        this.issuer = requireIdentifier(issuer, 512, "issuer");
        this.providerSubject = requireIdentifier(providerSubject, 255, "providerSubject");
    }

    private static String requireIdentifier(String value, int maxLength, String field) {
        if (value == null || value.isBlank() || !value.equals(value.strip())
                || value.codePointCount(0, value.length()) > maxLength) {
            throw new IllegalArgumentException("Invalid " + field);
        }
        return value;
    }

    /** Records the current claims after the login service has validated the provider identity. */
    public void recordAuthentication(Instant authenticatedAt, String email, boolean emailVerified,
                                     String displayName, String avatarUrl) {
        Objects.requireNonNull(authenticatedAt, "authenticatedAt");
        if (emailVerified && email == null) {
            throw new IllegalArgumentException("A verified provider email must be present");
        }
        if (email != null) {
            requireIdentifier(email, 320, "providerEmail");
        }
        if (displayName != null && displayName.codePointCount(0, displayName.length()) > 150) {
            throw new IllegalArgumentException("Provider display name exceeds 150 characters");
        }
        this.providerEmail = email;
        this.providerEmailVerified = emailVerified;
        this.providerDisplayName = displayName;
        this.providerAvatarUrl = avatarUrl;
        this.lastAuthenticatedAt = authenticatedAt;
    }

    public UUID getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public String getProvider() {
        return provider;
    }

    public String getIssuer() {
        return issuer;
    }

    public String getProviderSubject() {
        return providerSubject;
    }

    public String getProviderEmail() {
        return providerEmail;
    }

    public boolean isProviderEmailVerified() {
        return providerEmailVerified;
    }

    public String getProviderDisplayName() {
        return providerDisplayName;
    }

    public String getProviderAvatarUrl() {
        return providerAvatarUrl;
    }

    public String getProviderMetadata() {
        return providerMetadata;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getLastAuthenticatedAt() {
        return lastAuthenticatedAt;
    }
}
