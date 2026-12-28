
package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.CatalogItemResponse;
import com.vidzai.procurement.dto.SupplierCatalogUpdateRequest;
import com.vidzai.procurement.service.SupplierCatalogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/supplier-portal/catalog")
@PreAuthorize("hasRole('SUPPLIER')")
@Tag(name = "Supplier Portal Catalog", description = "Manage a supplier's own catalog")
public class SupplierPortalController {

    private final SupplierCatalogService service;

    public SupplierPortalController(SupplierCatalogService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Get the logged-in supplier's own catalog")
    public ResponseEntity<ApiResponse<List<CatalogItemResponse>>> getCatalog(
            @CurrentUser Long userId) {

        List<CatalogItemResponse> items =
                service.getSupplierPortalCatalog(userId);

        return ResponseEntity.ok(
                ApiResponse.success(items.size() + " catalog item(s) found", items));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update own product price, stock and lead time")
    public ResponseEntity<ApiResponse<CatalogItemResponse>> updateCatalogItem(
            @PathVariable("id") Long id,
            @CurrentUser Long userId,
            @Valid @RequestBody SupplierCatalogUpdateRequest request) {

        CatalogItemResponse updated =
                service.updateSupplierCatalogItem(userId, id, request);

        return ResponseEntity.ok(
                ApiResponse.success("Catalog item updated successfully", updated));
    }
}
