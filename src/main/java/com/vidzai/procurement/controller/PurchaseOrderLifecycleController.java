
package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.*;
import com.vidzai.procurement.exception.InvalidStatusException;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.SupplierEvaluationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    public ResponseEntity<?> updateStatus(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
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
    public ResponseEntity<?> receiveGoods(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @Valid @RequestBody ReceiptRequest request) {

        PurchaseOrderResponse response = lifecycleService.receiveGoods(
                id, userId, request.getItems());

        return ResponseEntity.ok(
                ApiResponse.success("Goods receipt recorded", response));
    }

    @PostMapping("/{id}/evaluation")
    public ResponseEntity<?> evaluateSupplier(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @Valid @RequestBody EvaluationRequest request) {

        EvaluationResponse response =
                evaluationService.evaluate(id, request, userId);

        return ResponseEntity.ok(
                ApiResponse.success("Supplier evaluated successfully", response));
    }

    @GetMapping("/{id}/timeline")
    public ResponseEntity<?> getTimeline(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId) {

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Purchase order timeline retrieved",
                        lifecycleService.getTimeline(id)
                )
        );
    }
    @PostMapping("/{id}/reminder")
    public ResponseEntity<?> sendReminder(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId) {

        String message = lifecycleService.sendReminder(id, userId);

        return ResponseEntity.ok(
                ApiResponse.success("Reminder sent successfully", message));
    }
}
