package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Finish a password reset with the emailed code and a new password. */
public record ResetPasswordRequest(
        @NotBlank(message = "Email can't be empty!")
        @Email(message = "Email is not valid!") String email,
        @NotBlank(message = "Code is required")
        @Pattern(regexp = "\\d{6}", message = "The code has 6 digits") String code,
        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 64, message = "Use 8 to 64 characters")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$",
                message = "Use at least 8 characters with a letter and a digit") String newPassword) {
}