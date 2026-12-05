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
