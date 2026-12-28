package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.CatalogItemRequest;
import com.vidzai.procurement.dto.CatalogItemResponse;
import com.vidzai.procurement.service.SupplierCatalogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/catalog")
@Tag(name = "Catalog", description = "Manage supplier catalog items")
public class CatalogController {

    private final SupplierCatalogService service;

    public CatalogController(SupplierCatalogService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Get catalog items for signed-in staff")
    public ResponseEntity<ApiResponse<List<CatalogItemResponse>>> getCatalog(
            @CurrentUser Long userId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long supplierId) {

        List<CatalogItemResponse> items =
                service.getCatalog(userId, categoryId, supplierId);

        return ResponseEntity.ok(
                ApiResponse.success(items.size() + " catalog item(s) found", items));
    }

    @GetMapping("/items")
    @Operation(summary = "Get distinct catalog item names")
    public ResponseEntity<ApiResponse<List<String>>> getItemNames(
            @RequestParam(required = false) Long categoryId) {

        List<String> items = service.getDistinctCatalogItemNames(categoryId);

        return ResponseEntity.ok(
                ApiResponse.success(items.size() + " item name(s) found", items));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Create a catalog item (PROCUREMENT_OFFICER or ADMIN)")
    public ResponseEntity<ApiResponse<CatalogItemResponse>> create(
            @CurrentUser Long userId,
            @Valid @RequestBody CatalogItemRequest request) {

        CatalogItemResponse created = service.createCatalogItem(userId, request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Catalog item created successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Update a catalog item (PROCUREMENT_OFFICER or ADMIN)")
    public ResponseEntity<ApiResponse<CatalogItemResponse>> update(
            @PathVariable("id") Long id,
            @CurrentUser Long userId,
            @Valid @RequestBody CatalogItemRequest request) {

        CatalogItemResponse updated =
                service.updateCatalogItem(userId, id, request);

        return ResponseEntity.ok(
                ApiResponse.success("Catalog item updated successfully", updated));
    }
}
