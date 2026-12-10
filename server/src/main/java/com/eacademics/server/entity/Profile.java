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
import java.util.UUID;
import java.util.regex.Pattern;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(schema = "users", name = "profiles")
@DynamicUpdate
public class Profile {

    private static final Pattern PHONE_NUMBER = Pattern.compile("[+][1-9][0-9]{7,14}");

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private Account account;

    @Column(name = "phone_number", length = 16)
    private String phoneNumber;

    @Column(name = "phone_verified_at")
    private Instant phoneVerifiedAt;

    @Column(length = 200)
    private String headline;

    @Column(columnDefinition = "text")
    private String bio;

    @Column(name = "avatar_url", columnDefinition = "text")
    private String avatarUrl;

    @Column(name = "cover_image_url", columnDefinition = "text")
    private String coverImageUrl;

    @Column(length = 150)
    private String location;

    @Column(name = "college_name", length = 200)
    private String collegeName;

    @Column(length = 150)
    private String branch;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Profile() {
        // Required by JPA.
    }

    public Profile(Account account) {
        this.account = Objects.requireNonNull(account, "account");
    }

    public void changePhoneNumber(String number) {
        if (number != null && !PHONE_NUMBER.matcher(number).matches()) {
            throw new IllegalArgumentException("Use an international phone number starting with +");
        }
        if (!Objects.equals(phoneNumber, number)) {
            phoneNumber = number;
            phoneVerifiedAt = null;
        }
    }

    public void updateCampusDetails(String collegeName, String branch, String headline) {
        updateCampusDetails(collegeName, branch, headline, this.bio, this.location, this.coverImageUrl);
    }

    public void updateCampusDetails(
            String collegeName,
            String branch,
            String headline,
            String bio,
            String location,
            String coverImageUrl) {
        this.collegeName = cleanOptional(collegeName, 200, "College name");
        this.branch = cleanOptional(branch, 150, "Branch");
        this.headline = cleanOptional(headline, 200, "Headline");
        this.bio = cleanOptional(bio, 1000, "Bio");
        this.location = cleanOptional(location, 150, "Location");
        this.coverImageUrl = cleanCoverImage(coverImageUrl);
    }

    private static String cleanCoverImage(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("preset:") && trimmed.matches("preset:[a-z0-9-]{2,32}")) {
            return trimmed;
        }
        if (trimmed.startsWith("https://") && !trimmed.contains(" ") && trimmed.length() <= 500) {
            return trimmed;
        }
        throw new IllegalArgumentException("Cover image must be a curated preset or valid https:// URL");
    }

    public void updateAvatarFromProvider(String providerAvatarUrl) {
        if (this.avatarUrl == null && providerAvatarUrl != null) {
            String trimmed = providerAvatarUrl.strip();
            if (trimmed.startsWith("https://") && !trimmed.contains(" ")) {
                this.avatarUrl = trimmed;
            }
        }
    }

    private static String cleanOptional(String value, int maxLength, String field) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.codePointCount(0, trimmed.length()) > maxLength) {
            throw new IllegalArgumentException(field + " exceeds " + maxLength + " characters");
        }
        return trimmed;
    }

    public UUID getUserId() {
        return userId;
    }

    public Account getAccount() {
        return account;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public Instant getPhoneVerifiedAt() {
        return phoneVerifiedAt;
    }

    public String getHeadline() {
        return headline;
    }

    public String getBio() {
        return bio;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getCoverImageUrl() {
        return coverImageUrl;
    }

    public String getLocation() {
        return location;
    }

    public String getCollegeName() {
        return collegeName;
    }

    public String getBranch() {
        return branch;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
