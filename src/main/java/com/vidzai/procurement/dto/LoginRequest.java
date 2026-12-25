package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What the sign-in form sends. */
@Getter
@Setter
@NoArgsConstructor
public class LoginRequest {

    @NotBlank(message = "Email can't be empty!")
    @Email(message = "Email is not valid!")
    private String email;

    @NotBlank(message = "Password can't be empty!")
    private String password;
}