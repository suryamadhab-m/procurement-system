package com.vidzai.procurement.dto;

import lombok.Getter;

import java.time.Instant;

/** What a successful sign-in returns: the token, when it expires, and who signed in. */
@Getter
public class LoginResponse {

    private final String token;
    private final Instant expiresAt;
    private final UserResponse user;

    public LoginResponse(String token, Instant expiresAt, UserResponse user) {
        this.token = token;
        this.expiresAt = expiresAt;
        this.user = user;
    }
}