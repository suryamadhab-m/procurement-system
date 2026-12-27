package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Start a password reset: a code is emailed if the address is registered. */
public record ForgotPasswordRequest(
        @NotBlank(message = "Email can't be empty!")
        @Email(message = "Email is not valid!") String email) {
}