package com.vidzai.procurement.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
public class PoItemRequest {

    @NotNull(message = "Requisition item is required")
    private Long requisitionItemId;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    @Digits(integer = 10, fraction = 2, message = "Quantity can have at most 2 decimal places")
    private BigDecimal quantity;

    @NotNull(message = "Unit price is required")
    @Positive(message = "Unit price must be greater than zero")
    @Digits(integer = 13, fraction = 2, message = "Unit price can have at most 2 decimal places")
    private BigDecimal unitPrice;

    /* GST slab in India: 0, 5, 12, 18 or 28. Default 18. */
    @DecimalMin(value = "0.00", message = "GST % cannot be negative")
    @DecimalMax(value = "28.00", message = "GST % can be at most 28")
    @Digits(integer = 3, fraction = 2, message = "GST % can have at most 2 decimal places")
    private BigDecimal taxPercent = new BigDecimal("18.00");
}