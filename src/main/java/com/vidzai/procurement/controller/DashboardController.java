package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.DashboardSummaryResponse;
import com.vidzai.procurement.dto.LiveOrdersResponse;
import com.vidzai.procurement.service.DashboardSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "Role-aware procurement dashboard summary")
public class DashboardController {

    private final DashboardSummaryService dashboardSummaryService;

    public DashboardController(DashboardSummaryService dashboardSummaryService) {
        this.dashboardSummaryService = dashboardSummaryService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Dashboard counts, spend, budget, suppliers, recent orders and next delivery")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> summary(
            @CurrentUser Long userId) {

        return ResponseEntity.ok(ApiResponse.success(
                "Dashboard summary loaded",
                dashboardSummaryService.getSummary(userId)
        ));
    }

    @GetMapping("/live-orders")
    @Operation(summary = "Live open purchase orders and delivery progress")
    public ResponseEntity<ApiResponse<LiveOrdersResponse>> liveOrders(
            @CurrentUser Long userId) {

        return ResponseEntity.ok(ApiResponse.success(
                "Live orders loaded",
                dashboardSummaryService.getLiveOrders(userId)
        ));
    }
}