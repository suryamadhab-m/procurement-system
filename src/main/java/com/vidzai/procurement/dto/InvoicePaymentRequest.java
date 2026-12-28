package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Finance records how and when the supplier was paid. */
public record InvoicePaymentRequest(
        @NotNull(message = "Payment method is required")
        String method,

        @NotBlank(message = "Transaction or cheque reference is required")
        @Size(max = 100, message = "Reference must be at most 100 characters")
        String reference,

        @NotNull(message = "Payment date is required")
        @PastOrPresent(message = "Payment date cannot be in the future")
        LocalDate paidOn) {
}
