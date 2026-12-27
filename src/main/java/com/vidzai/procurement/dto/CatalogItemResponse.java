package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.SupplierProduct;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
public class CatalogItemResponse {

    private Long id;
    private Long supplierId;
    private String supplierName;
    private Long categoryId;
    private String categoryName;
    private String itemName;
    private String unit;
    private BigDecimal unitPrice;
    private BigDecimal availableQty;
    private Integer leadTimeDays;
    private boolean active;
    private LocalDateTime updatedAt;

    public static CatalogItemResponse from(SupplierProduct product) {

        CatalogItemResponse response = new CatalogItemResponse();

        response.setId(product.getId());
        response.setSupplierId(product.getSupplier().getId());
        response.setSupplierName(product.getSupplier().getLegalName());
        response.setCategoryId(product.getCategory().getId());
        response.setCategoryName(product.getCategory().getName());
        response.setItemName(product.getItemName());
        response.setUnit(product.getUnit());
        response.setUnitPrice(product.getUnitPrice());
        response.setAvailableQty(product.getAvailableQty());
        response.setLeadTimeDays(product.getLeadTimeDays());
        response.setActive(product.isActive());
        response.setUpdatedAt(product.getUpdatedAt());

        return response;
    }

}
