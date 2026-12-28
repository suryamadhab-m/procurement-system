package com.vidzai.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record SupplierDeliveryRequest(
        @NotEmpty(message = "At least one receipt line is required")
        List<@Valid ReceiptLine> lines) {
}
