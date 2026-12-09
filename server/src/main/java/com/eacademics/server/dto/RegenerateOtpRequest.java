package com.eacademics.server.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record RegenerateOtpRequest(
        @Min(value = 5, message = "OTP validity must be between 5 and 10 minutes")
        @Max(value = 10, message = "OTP validity must be between 5 and 10 minutes")
        Integer otpValidityMinutes) {
}
