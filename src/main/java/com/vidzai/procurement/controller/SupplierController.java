package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.SupplierRequest;
import com.vidzai.procurement.dto.SupplierResponse;
import com.vidzai.procurement.dto.SupplierStatusRequest;
import com.vidzai.procurement.service.SupplierService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/suppliers")
@Tag(name = "Suppliers", description = "Register, view, update and manage suppliers")
public class SupplierController {

    private final SupplierService service;

    public SupplierController(SupplierService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Register a new supplier (PROCUREMENT_OFFICER or ADMIN, status PENDING_VERIFICATION)")
    public ResponseEntity<ApiResponse<SupplierResponse>> create(
            @CurrentUser Long userId,
            @Valid @RequestBody SupplierRequest request) {

        SupplierResponse created = service.create(request, userId);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Supplier created successfully", created));
    }

    @GetMapping
    @Operation(summary = "Get all suppliers, optionally filtered by status and/or category")
    public ResponseEntity<ApiResponse<List<SupplierResponse>>> getAll(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "categoryId", required = false) Long categoryId) {

        List<SupplierResponse> suppliers = service.getAll(status, categoryId);

        return ResponseEntity.ok(ApiResponse.success(suppliers.size() + " supplier(s) found", suppliers));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get supplier by ID")
    public ResponseEntity<ApiResponse<SupplierResponse>> getById(@PathVariable("id") Long id) {

        return ResponseEntity.ok(ApiResponse.success("Supplier found", service.getById(id)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Update supplier details (not allowed for BLACKLISTED suppliers)")
    public ResponseEntity<ApiResponse<SupplierResponse>> update(
            @PathVariable("id") Long id,
            @CurrentUser Long userId,
            @Valid @RequestBody SupplierRequest request) {

        return ResponseEntity.ok(ApiResponse.success("Supplier updated successfully",
                service.update(id, request, userId)));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Verify (ACTIVE), suspend or blacklist a supplier; remarks required to suspend or blacklist")
    public ResponseEntity<ApiResponse<SupplierResponse>> changeStatus(
            @PathVariable("id") Long id,
            @CurrentUser Long userId,
            @Valid @RequestBody SupplierStatusRequest request) {

        SupplierResponse updated = service.changeStatus(id, request, userId);

        return ResponseEntity.ok(ApiResponse.success("Supplier status updated to " + updated.getStatus(), updated));
    }
}