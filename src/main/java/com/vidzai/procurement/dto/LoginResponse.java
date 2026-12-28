package com.vidzai.procurement.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;

import java.time.Instant;

/**
 * What sign-in returns. Two shapes:
 *  - otpRequired = true : the password was right and a code was emailed (challengeId, maskedEmail)
 *  - otpRequired = false: signed in (token, expiresAt, user)
 * Empty fields are left out of the JSON.
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LoginResponse {

    private final boolean otpRequired;
    private final String challengeId;
    private final String maskedEmail;
    private final Integer expiresInSeconds;
    private final String token;
    private final Instant expiresAt;
    private final UserResponse user;

    private LoginResponse(boolean otpRequired, String challengeId, String maskedEmail,
                          Integer expiresInSeconds, String token, Instant expiresAt,
                          UserResponse user) {
        this.otpRequired = otpRequired;
        this.challengeId = challengeId;
        this.maskedEmail = maskedEmail;
        this.expiresInSeconds = expiresInSeconds;
        this.token = token;
        this.expiresAt = expiresAt;
        this.user = user;
    }

    /** Signed in: the token. */
    public LoginResponse(String token, Instant expiresAt, UserResponse user) {
        this(false, null, null, null, token, expiresAt, user);
    }

    /** Password correct, a code was emailed. */
    public static LoginResponse otp(String challengeId, String maskedEmail, int seconds) {
        return new LoginResponse(true, challengeId, maskedEmail, seconds, null, null, null);
    }
}