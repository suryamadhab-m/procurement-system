package com.vidzai.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** A supplier's quotation: a unit price (before GST) for every item, and the delivery time in days. */
public record QuoteSubmit(
        @NotNull(message = "Enter the delivery time") @Min(1) @Max(365) Integer deliveryDays,
        @Size(max = 500) String note,
        @NotEmpty(message = "Enter a price for every item") List<@Valid Line> lines) {

    public record Line(
            @NotNull Long requisitionItemId,
            @NotNull @DecimalMin(value = "0.01", message = "Price must be more than 0") BigDecimal unitPrice) {
    }
}
