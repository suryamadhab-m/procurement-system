package com.vidzai.procurement.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Admin changes the supplier scoring weights (must add up to 100), turns escalation on or off, and sets the
 * supplier rating below which Admin is asked to review a supplier (optional; null keeps the current value).
 */
public record SettingsUpdateRequest(
        @NotNull @Min(0) @Max(100) Integer price,
        @NotNull @Min(0) @Max(100) Integer rating,
        @NotNull @Min(0) @Max(100) Integer onTime,
        @NotNull @Min(0) @Max(100) Integer delivery,
        @NotNull Boolean escalationEnabled,
        @DecimalMin(value = "1.0", message = "Review rating must be between 1 and 5")
        @DecimalMax(value = "5.0", message = "Review rating must be between 1 and 5")
        BigDecimal reviewRating) {
}
