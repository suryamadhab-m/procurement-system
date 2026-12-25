package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.LoginRequest;
import com.vidzai.procurement.dto.LoginResponse;
import com.vidzai.procurement.dto.UserResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Sign in with email and password; get the signed-in user. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Sign in and get a JWT token")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with email and password (demo password: Demo@123)")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Signed in", authService.login(request)));
    }

    @GetMapping("/me")
    @Operation(summary = "The signed-in user (needs the token)")
    public ResponseEntity<ApiResponse<UserResponse>> me(@CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Signed-in user", authService.me(userId)));
    }
}