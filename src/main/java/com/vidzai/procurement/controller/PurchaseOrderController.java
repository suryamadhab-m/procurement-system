package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.CreatePurchaseOrderRequest;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.service.PurchaseOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

/*
 * Create and read purchase orders.
 * Status changes (send, confirm, receive, close, cancel) are in
 * Shahiti's PurchaseOrderLifecycleController, on the same base path.
 */
@RestController
@RequestMapping("/api/purchase-orders")
@Tag(name = "Purchase Orders", description = "Create purchase orders from approved requisitions and read them")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    public PurchaseOrderController(PurchaseOrderService purchaseOrderService) {
        this.purchaseOrderService = purchaseOrderService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Create a purchase order from an APPROVED requisition (Procurement Officer, Admin)")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> create(
            @CurrentUser Long userId,
            @Valid @RequestBody CreatePurchaseOrderRequest request) {
        PurchaseOrderResponse created = purchaseOrderService.create(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Purchase order " + created.getPoNumber() + " created", created));
    }

    @GetMapping
    @Operation(summary = "List purchase orders, newest first, optionally by status")
    public ResponseEntity<ApiResponse<List<PurchaseOrderResponse>>> getAll(
            @CurrentUser Long userId,
            @RequestParam(name = "status", required = false) String status) {
        List<PurchaseOrderResponse> orders = purchaseOrderService.getAll(status, userId);
        return ResponseEntity.ok(ApiResponse.success(orders.size() + " purchase order(s) found", orders));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a purchase order by ID")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> getById(
            @CurrentUser Long userId,
            @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Purchase order found", purchaseOrderService.getById(id, userId)));
    }
}