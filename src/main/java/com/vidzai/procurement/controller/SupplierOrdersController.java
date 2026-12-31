package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.SupplierDeliveryRequest;
import com.vidzai.procurement.dto.SupplierDispatchRequest;
import com.vidzai.procurement.dto.SupplierRejectRequest;
import com.vidzai.procurement.dto.SupplierOrderResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.SupplierOrdersService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/supplier/orders")
@PreAuthorize("hasRole('SUPPLIER')")
@Tag(name = "Supplier Orders", description = "Orders belonging to the signed-in supplier")
public class SupplierOrdersController {

    private final SupplierOrdersService supplierOrdersService;

    public SupplierOrdersController(SupplierOrdersService supplierOrdersService) {
        this.supplierOrdersService = supplierOrdersService;
    }

    @GetMapping
    @Operation(summary = "List purchase orders for the signed-in supplier")
    public ResponseEntity<ApiResponse<List<SupplierOrderResponse>>> getOrders(
            @CurrentUser Long userId) {
        List<SupplierOrderResponse> orders = supplierOrdersService.getOrders(userId);
        return ResponseEntity.ok(ApiResponse.success(
                orders.size() + " supplier order(s) found", orders));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an order belonging to the signed-in supplier")
    public ResponseEntity<ApiResponse<SupplierOrderResponse>> getOrder(
            @CurrentUser Long userId, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Supplier order found", supplierOrdersService.getOrder(userId, id)));
    }

    @PostMapping("/{id}/accept")
    @Operation(summary = "Accept a sent purchase order")
    public ResponseEntity<ApiResponse<SupplierOrderResponse>> accept(
            @CurrentUser Long userId, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Purchase order accepted", supplierOrdersService.accept(userId, id)));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a sent purchase order with a reason; another supplier is chosen automatically")
    public ResponseEntity<ApiResponse<SupplierOrderResponse>> reject(
            @CurrentUser Long userId, @PathVariable Long id,
            @Valid @RequestBody SupplierRejectRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Purchase order rejected",
                supplierOrdersService.reject(userId, id, request.reason())));
    }

    @PostMapping("/{id}/processing")
    @Operation(summary = "Start processing an accepted purchase order")
    public ResponseEntity<ApiResponse<SupplierOrderResponse>> startProcessing(
            @CurrentUser Long userId, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Purchase order processing started",
                supplierOrdersService.startProcessing(userId, id)));
    }

    @PostMapping("/{id}/dispatch")
    @Operation(summary = "Dispatch a processing purchase order")
    public ResponseEntity<ApiResponse<SupplierOrderResponse>> dispatch(
            @CurrentUser Long userId, @PathVariable Long id,
            @Valid @RequestBody SupplierDispatchRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Purchase order dispatched",
                supplierOrdersService.dispatch(userId, id, request.trackingReference())));
    }

    @PostMapping("/{id}/deliveries")
    @Operation(summary = "Record delivered quantities for an order")
    public ResponseEntity<ApiResponse<SupplierOrderResponse>> recordDeliveries(
            @CurrentUser Long userId, @PathVariable Long id,
            @Valid @RequestBody SupplierDeliveryRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Delivery recorded",
                supplierOrdersService.recordDeliveries(userId, id, request.lines())));
    }
}
