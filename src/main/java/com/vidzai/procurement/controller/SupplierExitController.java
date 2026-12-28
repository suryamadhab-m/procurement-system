package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.DecisionNoteRequest;
import com.vidzai.procurement.dto.ExitRequestCreate;
import com.vidzai.procurement.dto.PartnershipResponse;
import com.vidzai.procurement.dto.SupplierExitResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.SupplierExitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Supplier Partnership", description = "A supplier asks to end the partnership; Admin decides")
public class SupplierExitController {

    private final SupplierExitService supplierExitService;

    public SupplierExitController(SupplierExitService supplierExitService) {
        this.supplierExitService = supplierExitService;
    }

    // ----- supplier portal -----

    @GetMapping("/api/supplier/partnership")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "My partnership status, open orders and exit requests")
    public ResponseEntity<ApiResponse<PartnershipResponse>> partnership(@CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Partnership loaded",
                supplierExitService.partnership(userId)));
    }

    @PostMapping("/api/supplier/partnership/exit")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "Ask to end the partnership (reason + last working date)")
    public ResponseEntity<ApiResponse<SupplierExitResponse>> requestExit(
            @CurrentUser Long userId, @Valid @RequestBody ExitRequestCreate body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Request sent to Admin", supplierExitService.requestExit(userId, body)));
    }

    @PostMapping("/api/supplier/partnership/exit/{id}/withdraw")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "Withdraw my pending request")
    public ResponseEntity<ApiResponse<SupplierExitResponse>> withdraw(
            @CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Request withdrawn",
                supplierExitService.withdraw(userId, id)));
    }

    // ----- Admin -----

    @GetMapping("/api/supplier-exits")
    @PreAuthorize("hasAnyRole('ADMIN','PROCUREMENT_OFFICER')")
    @Operation(summary = "Exit requests from suppliers (optional status=PENDING|APPROVED|REJECTED|WITHDRAWN)")
    public ResponseEntity<ApiResponse<List<SupplierExitResponse>>> list(
            @CurrentUser Long userId, @RequestParam(value = "status", required = false) String status) {
        List<SupplierExitResponse> list = supplierExitService.list(userId, status);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " request(s) found", list));
    }

    @PostMapping("/api/supplier-exits/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Approve: the supplier becomes INACTIVE (409 while it has open orders)")
    public ResponseEntity<ApiResponse<SupplierExitResponse>> approve(
            @CurrentUser Long userId, @PathVariable("id") Long id,
            @Valid @RequestBody(required = false) DecisionNoteRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Partnership ended",
                supplierExitService.approve(userId, id, body == null ? null : body.note())));
    }

    @PostMapping("/api/supplier-exits/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Reject with a note")
    public ResponseEntity<ApiResponse<SupplierExitResponse>> reject(
            @CurrentUser Long userId, @PathVariable("id") Long id,
            @Valid @RequestBody DecisionNoteRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Request rejected",
                supplierExitService.reject(userId, id, body.note())));
    }
}
