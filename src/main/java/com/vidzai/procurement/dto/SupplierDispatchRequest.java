package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupplierDispatchRequest(
        @NotBlank(message = "Tracking reference is required")
        @Size(max = 100, message = "Tracking reference must be at most 100 characters")
        String trackingReference) {
}
