package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.PurchaseRequestDto;
import com.vidzai.procurement.dto.PurchaseRequestResponse;
import com.vidzai.procurement.dto.StatusUpdateDto;
import com.vidzai.procurement.service.PurchaseRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for purchase requests.
 * The controller only handles HTTP: it validates the body (@Valid) and calls the service.
 */
@RestController
@RequestMapping("/api/purchase-requests")
@Tag(name = "Purchase Requests", description = "Create, view, update and change status of purchase requests")
public class PurchaseRequestController {

    private final PurchaseRequestService service;

    public PurchaseRequestController(PurchaseRequestService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "1. Create a purchase request (status is set to PENDING automatically)")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> create(@Valid @RequestBody PurchaseRequestDto dto) {
        PurchaseRequestResponse created = service.create(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Purchase request created successfully", created));
    }

    @GetMapping
    @Operation(summary = "2. Get all purchase requests")
    public ResponseEntity<ApiResponse<List<PurchaseRequestResponse>>> getAll() {
        List<PurchaseRequestResponse> all = service.getAll();
        return ResponseEntity.ok(ApiResponse.success(all.size() + " purchase request(s) found", all));
    }

    @GetMapping("/{id}")
    @Operation(summary = "3. Get a purchase request by ID")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> getById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Purchase request found", service.getById(id)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "4. Update purchase request details (only PENDING requests)")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> update(@PathVariable("id") Long id,
                                                                       @Valid @RequestBody PurchaseRequestDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Purchase request updated successfully", service.update(id, dto)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "5. Change status to APPROVED, REJECTED or CANCELLED (only PENDING requests)")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> updateStatus(@PathVariable("id") Long id,
                                                                             @Valid @RequestBody StatusUpdateDto dto) {
        PurchaseRequestResponse updated = service.updateStatus(id, dto.getStatus());
        return ResponseEntity.ok(ApiResponse.success("Status updated to " + updated.getStatus(), updated));
    }
}
