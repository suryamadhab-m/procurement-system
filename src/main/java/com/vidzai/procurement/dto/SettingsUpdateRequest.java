package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Admin changes the supplier scoring weights (must add up to 100) and turns escalation on or off. */
public record SettingsUpdateRequest(
        @NotNull @Min(0) @Max(100) Integer price,
        @NotNull @Min(0) @Max(100) Integer rating,
        @NotNull @Min(0) @Max(100) Integer onTime,
        @NotNull @Min(0) @Max(100) Integer delivery,
        @NotNull Boolean escalationEnabled) {
}
