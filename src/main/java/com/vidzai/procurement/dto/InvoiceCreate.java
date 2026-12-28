package com.vidzai.procurement.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Supplier submits an invoice for goods already delivered. */
public record InvoiceCreate(
        @NotNull(message = "Choose the purchase order")
        Long poId,

        @NotBlank(message = "Invoice number is required")
        @Size(max = 50, message = "Invoice number must be at most 50 characters")
        String invoiceNumber,

        @NotNull(message = "Invoice date is required")
        @PastOrPresent(message = "Invoice date cannot be in the future")
        LocalDate invoiceDate,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be more than zero")
        BigDecimal amount) {
}
