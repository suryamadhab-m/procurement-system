package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of POST /api/supplier/orders/{id}/reject. */
public record SupplierRejectRequest(
        @NotBlank(message = "Give a reason for rejecting the order")
        @Size(max = 450, message = "Reason must be at most 450 characters")
        String reason) {
}
