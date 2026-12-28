
package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.*;
import com.vidzai.procurement.exception.InvalidStatusException;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.SupplierEvaluationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/purchase-orders")
public class PurchaseOrderLifecycleController {

    private final PurchaseOrderLifecycleService lifecycleService;
    private final SupplierEvaluationService evaluationService;

    public PurchaseOrderLifecycleController(
            PurchaseOrderLifecycleService lifecycleService,
            SupplierEvaluationService evaluationService) {
        this.lifecycleService = lifecycleService;
        this.evaluationService = evaluationService;
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    public ResponseEntity<?> updateStatus(
            @PathVariable Long id,
            @CurrentUser Long userId,
            @Valid @RequestBody PoStatusRequest request) {

        String status = request.getStatus().trim().toUpperCase();

        PurchaseOrderResponse response = switch (status) {
            case "SENT" -> lifecycleService.sendPo(id, userId);
            case "CONFIRMED" -> lifecycleService.confirmPo(id, userId);
            case "CANCELLED" ->
                    lifecycleService.cancelPo(id, userId, request.getRemarks());
            case "CLOSED" -> lifecycleService.closePo(id, userId);
            default -> throw new InvalidStatusException(
                    "Invalid purchase order status: " + status);
        };

        return ResponseEntity.ok(
                ApiResponse.success("Purchase order status updated", response));
    }

    @PostMapping("/{id}/receipts")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    public ResponseEntity<?> receiveGoods(
            @PathVariable Long id,
            @CurrentUser Long userId,
            @Valid @RequestBody ReceiptRequest request) {

        PurchaseOrderResponse response = lifecycleService.receiveGoods(
                id, userId, request.getItems());

        return ResponseEntity.ok(
                ApiResponse.success("Goods receipt recorded", response));
    }

    @PostMapping("/{id}/evaluation")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    public ResponseEntity<?> evaluateSupplier(
            @PathVariable Long id,
            @CurrentUser Long userId,
            @Valid @RequestBody EvaluationRequest request) {

        EvaluationResponse response =
                evaluationService.evaluate(id, request, userId);

        return ResponseEntity.ok(
                ApiResponse.success("Supplier evaluated successfully", response));
    }

    @GetMapping("/{id}/timeline")
    public ResponseEntity<?> getTimeline(
            @PathVariable Long id,
            @CurrentUser Long userId) {

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Purchase order timeline retrieved",
                        lifecycleService.getTimeline(id)
                )
        );
    }
    @PostMapping("/{id}/reminder")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    public ResponseEntity<?> sendReminder(
            @PathVariable Long id,
            @CurrentUser Long userId) {

        String message = lifecycleService.sendReminder(id, userId);

        return ResponseEntity.ok(
                ApiResponse.success("Reminder sent successfully", message));
    }
}
