package com.vidzai.procurement.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Procurement rejects part of a delivered line at inspection. reason: DAMAGED, WRONG_ITEM, QUALITY_ISSUE, EXPIRED, OTHER. */
public record ReturnCreate(
        @NotNull(message = "Choose the item") Long poItemId,
        @NotNull @DecimalMin(value = "0.01", message = "Quantity must be more than 0") BigDecimal quantity,
        @NotBlank(message = "Choose a reason") String reason,
        @Size(max = 500) String details) {
}
