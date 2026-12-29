package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.DelegationCreate;
import com.vidzai.procurement.dto.DelegationOverview;
import com.vidzai.procurement.dto.DelegationResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.DelegationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/delegations")
@PreAuthorize("hasAnyRole('MANAGER','PROCUREMENT_OFFICER','FINANCE','ADMIN')")
@Tag(name = "Approval Delegation", description = "Hand your approvals to a colleague while you are away")
public class DelegationController {

    private final DelegationService delegationService;

    public DelegationController(DelegationService delegationService) {
        this.delegationService = delegationService;
    }

    @GetMapping
    @Operation(summary = "My delegations (given and received) and the colleagues I can choose")
    public ResponseEntity<ApiResponse<DelegationOverview>> overview(@CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Delegations loaded", delegationService.overview(userId)));
    }

    @PostMapping
    @Operation(summary = "Hand my approvals to a colleague for some dates")
    public ResponseEntity<ApiResponse<DelegationResponse>> create(
            @CurrentUser Long userId, @Valid @RequestBody DelegationCreate body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Approvals handed over", delegationService.create(userId, body)));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel one of my delegations")
    public ResponseEntity<ApiResponse<DelegationResponse>> cancel(@CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Delegation cancelled", delegationService.cancel(userId, id)));
    }
}
