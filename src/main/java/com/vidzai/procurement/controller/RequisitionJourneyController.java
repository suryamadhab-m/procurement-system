package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.JourneyResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.RequisitionJourneyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Requisitions", description = "Purchase requisitions")
public class RequisitionJourneyController {

    private final RequisitionJourneyService journeyService;

    public RequisitionJourneyController(RequisitionJourneyService journeyService) {
        this.journeyService = journeyService;
    }

    @GetMapping("/api/requisitions/{id}/journey")
    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','PROCUREMENT_OFFICER','FINANCE','ADMIN')")
    @Operation(summary = "Timeline of a request: created → approvals → PO → delivery → payment")
    public ResponseEntity<ApiResponse<JourneyResponse>> journey(@CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Journey loaded", journeyService.journey(userId, id)));
    }
}
