package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.SupplierScorecardResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.SupplierScorecardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Supplier Scorecard", description = "Rating, on-time %, late deliveries and complaints")
public class SupplierScorecardController {

    private final SupplierScorecardService scorecardService;

    public SupplierScorecardController(SupplierScorecardService scorecardService) {
        this.scorecardService = scorecardService;
    }

    @GetMapping("/api/supplier/scorecard")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "My scorecard (supplier portal)")
    public ResponseEntity<ApiResponse<SupplierScorecardResponse>> mine(@CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Scorecard loaded", scorecardService.mine(userId)));
    }

    @GetMapping("/api/suppliers/{id}/scorecard")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','FINANCE','ADMIN')")
    @Operation(summary = "A supplier's scorecard")
    public ResponseEntity<ApiResponse<SupplierScorecardResponse>> forSupplier(
            @CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Scorecard loaded", scorecardService.forSupplier(userId, id)));
    }
}
