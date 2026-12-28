package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.SupplierOrderResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.SupplierOrdersService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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
}
