package com.vidzai.procurement.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
public class CatalogItemRequest {

    @NotNull
    private Long supplierId;

    @NotNull
    private Long categoryId;

    @NotBlank
    private String itemName;

    @NotBlank
    private String unit;

    @NotNull
    @DecimalMin("0.01")
    private BigDecimal unitPrice;

    @NotNull
    @DecimalMin("0.00")
    private BigDecimal availableQty;

    @NotNull
    @Min(1)
    private Integer leadTimeDays;

    private Boolean active = true;
}
