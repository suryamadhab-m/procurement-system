package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ComplaintResolveRequest(
        @NotBlank(message = "Please write how it was resolved")
        @Size(max = 1000, message = "Resolution must be at most 1000 characters")
        String resolution) {
}
