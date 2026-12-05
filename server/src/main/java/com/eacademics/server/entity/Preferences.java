package com.eacademics.server.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "users", name = "preferences")
@DynamicUpdate
public class Preferences {

    private static final Pattern LANGUAGE_CODE = Pattern.compile("[a-z]{2,3}(-[A-Za-z0-9]{2,8})*");
    private static final Set<String> THEMES = Set.of("system", "light", "dark");

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private Account account;

    @Column(nullable = false, length = 10)
    private String language = "en";

    @Column(nullable = false, length = 64)
    private String timezone = "Asia/Kolkata";

    @Column(nullable = false, length = 10)
    private String theme = "system";

    @Column(name = "email_notifications", nullable = false)
    private boolean emailNotifications = true;

    @Column(name = "push_notifications", nullable = false)
    private boolean pushNotifications = true;

    @Column(name = "in_app_notifications", nullable = false)
    private boolean inAppNotifications = true;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Preferences() {
        // Required by JPA.
    }

    public Preferences(Account account) {
        this.account = Objects.requireNonNull(account, "account");
    }

    public void setLanguage(String language) {
        if (language == null || language.length() > 10 || !LANGUAGE_CODE.matcher(language).matches()) {
            throw new IllegalArgumentException("Invalid language code");
        }
        this.language = language;
    }

    public void setTimezone(String timezone) {
        if (timezone == null || timezone.isBlank() || !timezone.equals(timezone.strip())
                || timezone.codePointCount(0, timezone.length()) > 64) {
            throw new IllegalArgumentException("Invalid timezone");
        }
        this.timezone = timezone;
    }

    public void setTheme(String theme) {
        if (theme == null || !THEMES.contains(theme)) {
            throw new IllegalArgumentException("Theme must be system, light or dark");
        }
        this.theme = theme;
    }

    public UUID getUserId() {
        return userId;
    }

    public Account getAccount() {
        return account;
    }

    public String getLanguage() {
        return language;
    }

    public String getTimezone() {
        return timezone;
    }

    public String getTheme() {
        return theme;
    }

    public boolean isEmailNotifications() {
        return emailNotifications;
    }

    public void setEmailNotifications(boolean enabled) {
        this.emailNotifications = enabled;
    }

    public boolean isPushNotifications() {
        return pushNotifications;
    }

    public void setPushNotifications(boolean enabled) {
        this.pushNotifications = enabled;
    }

    public boolean isInAppNotifications() {
        return inAppNotifications;
    }

    public void setInAppNotifications(boolean enabled) {
        this.inAppNotifications = enabled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
