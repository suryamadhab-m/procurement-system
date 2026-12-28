package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.ForgotPasswordRequest;
import com.vidzai.procurement.dto.LoginRequest;
import com.vidzai.procurement.dto.LoginResponse;
import com.vidzai.procurement.dto.ResendOtpRequest;
import com.vidzai.procurement.dto.ResetPasswordRequest;
import com.vidzai.procurement.dto.UserResponse;
import com.vidzai.procurement.dto.VerifyOtpRequest;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Sign in (password, then emailed code), forgot password, and the signed-in user. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Sign in with password + emailed code and get a JWT token")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Step 1: email and password (demo password: Demo@123). Emails a 6-digit code when OTP is on")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        String message = response.isOtpRequired() ? "Code sent to " + response.getMaskedEmail() : "Signed in";
        return ResponseEntity.ok(ApiResponse.success(message, response));
    }

    @PostMapping("/verify-otp")
    @Operation(summary = "Step 2: the 6-digit code from the email. Returns the token")
    public ResponseEntity<ApiResponse<LoginResponse>> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Signed in", authService.verifyOtp(request)));
    }

    @PostMapping("/resend-otp")
    @Operation(summary = "Send a new code for the same sign-in (wait 30 seconds between codes)")
    public ResponseEntity<ApiResponse<LoginResponse>> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        return ResponseEntity.ok(ApiResponse.success("A new code was sent", authService.resendOtp(request)));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Email a password reset code (same answer for unknown emails)")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.success("If the email is registered, a code was sent", null));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Set a new password with the emailed reset code")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success("Password changed", null));
    }

    @GetMapping("/me")
    @Operation(summary = "The signed-in user (needs the token)")
    public ResponseEntity<ApiResponse<UserResponse>> me(@CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Signed-in user", authService.me(userId)));
    }
}