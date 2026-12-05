package com.eacademics.server.entity;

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
import jakarta.persistence.UniqueConstraint;
import java.net.URI;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "users", name = "social_links", uniqueConstraints = @UniqueConstraint(
        name = "uq_user_social_link", columnNames = {"user_id", "platform", "url"}))
@DynamicUpdate
public class SocialLink {

    public enum Visibility {
        PUBLIC, CONNECTIONS, PRIVATE
    }

    private static final Pattern PLATFORM_SLUG = Pattern.compile("[a-z][a-z0-9_-]{0,29}");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private Account account;

    @Column(nullable = false, length = 30)
    private String platform;

    @Column(nullable = false, columnDefinition = "text")
    private String url;

    @Column(length = 100)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Visibility visibility = Visibility.PRIVATE;

    @Column(name = "display_order", nullable = false)
    private short displayOrder;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected SocialLink() {
        // Required by JPA.
    }

    public SocialLink(Account account, String platform, String url) {
        this.account = Objects.requireNonNull(account, "account");
        changeDestination(platform, url);
    }

    public void changeDestination(String platform, String url) {
        if (platform == null || !PLATFORM_SLUG.matcher(platform).matches()) {
            throw new IllegalArgumentException("Invalid social platform identifier");
        }
        URI destination = URI.create(Objects.requireNonNull(url, "url"));
        String scheme = destination.getScheme();
        if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                || destination.getHost() == null) {
            throw new IllegalArgumentException("Social links require an HTTP or HTTPS URL with a host");
        }
        this.platform = platform;
        this.url = url;
    }

    public void setLabel(String label) {
        if (label != null && label.codePointCount(0, label.length()) > 100) {
            throw new IllegalArgumentException("Label exceeds 100 characters");
        }
        this.label = label;
    }

    public void setVisibility(Visibility visibility) {
        this.visibility = Objects.requireNonNull(visibility, "visibility");
    }

    public void setDisplayOrder(int displayOrder) {
        if (displayOrder < 0 || displayOrder > Short.MAX_VALUE) {
            throw new IllegalArgumentException("Display order must be between 0 and 32767");
        }
        this.displayOrder = (short) displayOrder;
    }

    public UUID getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public String getPlatform() {
        return platform;
    }

    public String getUrl() {
        return url;
    }

    public String getLabel() {
        return label;
    }

    public Visibility getVisibility() {
        return visibility;
    }

    public short getDisplayOrder() {
        return displayOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
