package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** The code the user typed, for the challenge returned by sign-in. */
public record VerifyOtpRequest(
        @NotBlank(message = "challengeId is required") String challengeId,
        @NotBlank(message = "Code is required")
        @Pattern(regexp = "\\d{6}", message = "The code has 6 digits") String code) {
}