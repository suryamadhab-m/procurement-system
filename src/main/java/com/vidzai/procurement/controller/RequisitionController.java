package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.service.RequisitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requisitions")
@PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','PROCUREMENT_OFFICER','FINANCE','ADMIN')")
@Tag(name = "Requisitions", description = "Create and manage purchase requisitions")
public class RequisitionController {

    private final RequisitionService requisitionService;

    public RequisitionController(RequisitionService requisitionService) {
        this.requisitionService = requisitionService;
    }

    @PostMapping
    @Operation(summary = "Create a draft requisition")
    public ResponseEntity<ApiResponse<RequisitionResponse>> create(
            @CurrentUser Long userId,
            @Valid @RequestBody RequisitionRequest request) {
        RequisitionResponse created = requisitionService.create(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Requisition created successfully", created));
    }

    @GetMapping
    @Operation(summary = "List requisitions visible to the current user")
    public ResponseEntity<ApiResponse<List<RequisitionResponse>>> getAll(
            @CurrentUser Long userId,
            @RequestParam(value = "status", required = false) String status) {
        List<RequisitionResponse> requisitions = requisitionService.getAll(status, userId);
        return ResponseEntity.ok(ApiResponse.success(
                requisitions.size() + " requisition(s) found", requisitions));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a requisition by ID")
    public ResponseEntity<ApiResponse<RequisitionResponse>> getById(
            @CurrentUser Long userId,
            @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Requisition found", requisitionService.getById(id, userId)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a draft or returned requisition")
    public ResponseEntity<ApiResponse<RequisitionResponse>> update(
            @CurrentUser Long userId,
            @PathVariable("id") Long id,
            @Valid @RequestBody RequisitionRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Requisition updated successfully", requisitionService.update(id, request, userId)));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit a draft or returned requisition for approval")
    public ResponseEntity<ApiResponse<RequisitionResponse>> submit(
            @CurrentUser Long userId,
            @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Requisition submitted for approval", requisitionService.submit(id, userId)));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an eligible requisition")
    public ResponseEntity<ApiResponse<RequisitionResponse>> cancel(
            @CurrentUser Long userId,
            @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Requisition cancelled successfully", requisitionService.cancel(id, userId)));
    }
}
