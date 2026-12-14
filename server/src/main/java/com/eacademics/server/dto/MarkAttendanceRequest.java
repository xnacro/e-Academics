package com.eacademics.server.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record MarkAttendanceRequest(
        @NotNull(message = "Student user id is required")
        UUID studentUserId,

        @NotBlank(message = "OTP is required")
        @Pattern(regexp = "^[0-9]{6}$", message = "OTP must be a 6-digit numeric code")
        String otp,

        @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
        @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
        Double latitude,

        @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
        @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
        Double longitude,

        @Positive(message = "GPS accuracy must be positive")
        Double gpsAccuracyMeters,

        Instant locationCapturedAt,

        Boolean allowUnverifiedLocation,

        @Size(max = 200, message = "Location failure reason cannot exceed 200 characters")
        String locationFailureReason) {

    public MarkAttendanceRequest(
            UUID studentUserId,
            String otp,
            Double latitude,
            Double longitude,
            Double gpsAccuracyMeters,
            Instant locationCapturedAt) {
        this(studentUserId, otp, latitude, longitude, gpsAccuracyMeters, locationCapturedAt, null, null);
    }
}
