package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.CreateUserRequest;
import com.vidzai.procurement.dto.UpdateRolesRequest;
import com.vidzai.procurement.dto.UserActiveRequest;
import com.vidzai.procurement.dto.UserResponse;
import com.vidzai.procurement.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

/** Users: staff can list and view; only an ADMIN can create users, change roles or (de)activate them. */
@RestController
@RequestMapping("/api")
@Tag(name = "Users", description = "List users, and (ADMIN only) create users and change roles")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // Staff only: a supplier portal login must not see the company's staff list
    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','PROCUREMENT_OFFICER','FINANCE','ADMIN')")
    @GetMapping("/users")
    @Operation(summary = "List all users (no passwords are ever returned)")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAll() {
        List<UserResponse> users = userService.getAll();
        return ResponseEntity.ok(ApiResponse.success(users.size() + " user(s) found", users));
    }

    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','PROCUREMENT_OFFICER','FINANCE','ADMIN')")
    @GetMapping("/users/{id}")
    @Operation(summary = "Get one user by ID")
    public ResponseEntity<ApiResponse<UserResponse>> getById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("User found", userService.getById(id)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/admin/users")
    @Operation(summary = "Create a user (ADMIN only, send X-User-Id 5)")
    public ResponseEntity<ApiResponse<UserResponse>> create(@CurrentUser Long userId,
                                                            @Valid @RequestBody CreateUserRequest request) {
        UserResponse created = userService.create(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User created successfully", created));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/users/{id}/roles")
    @Operation(summary = "Replace a user's roles (ADMIN only)")
    public ResponseEntity<ApiResponse<UserResponse>> updateRoles(@CurrentUser Long userId,
                                                                 @PathVariable("id") Long id,
                                                                 @Valid @RequestBody UpdateRolesRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Roles updated successfully",
                userService.updateRoles(id, request.getRoles(), userId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/admin/users/{id}/active")
    @Operation(summary = "Activate or deactivate a user (ADMIN only); a deactivated user cannot sign in")
    public ResponseEntity<ApiResponse<UserResponse>> setActive(@CurrentUser Long userId,
                                                               @PathVariable("id") Long id,
                                                               @Valid @RequestBody UserActiveRequest request) {
        UserResponse updated = userService.setActive(id, request.active(), userId);
        return ResponseEntity.ok(ApiResponse.success(
                updated.isActive() ? "User activated" : "User deactivated", updated));
    }
}
