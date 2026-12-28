package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;

/** Ask for a new code for the same sign-in. */
public record ResendOtpRequest(
        @NotBlank(message = "challengeId is required") String challengeId) {
}