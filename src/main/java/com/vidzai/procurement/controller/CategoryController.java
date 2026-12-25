
package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.CategoryRequest;
import com.vidzai.procurement.entity.Category;
import com.vidzai.procurement.service.CategoryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@Tag(name = "Categories", description = "View and create supplier categories")
public class CategoryController {

    private final CategoryService service;

    public CategoryController(CategoryService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Get all active categories")
    public ResponseEntity<ApiResponse<List<Category>>> list() {

        List<Category> categories = service.list();

        return ResponseEntity.ok(ApiResponse.success(
                categories.size() + " category(s) found", categories));
    }

    @PostMapping
    @Operation(summary = "Create a new category (ADMIN only)")
    public ResponseEntity<ApiResponse<Category>> create(
            @CurrentUser Long userId,
            @Valid @RequestBody CategoryRequest request) {

        Category created = service.create(request, userId);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Category created successfully", created));
    }
}
