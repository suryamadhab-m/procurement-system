package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** New complaint. poNumber is optional (e.g. PO-2026-00001). */
public record ComplaintCreate(
        @NotNull(message = "Category is required")
        String category,

        @NotBlank(message = "Subject is required")
        @Size(max = 150, message = "Subject must be at most 150 characters")
        String subject,

        @NotBlank(message = "Please describe the problem")
        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        @Size(max = 30)
        String poNumber) {
}
