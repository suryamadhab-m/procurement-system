package com.vidzai.procurement.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Supplier's request to end the partnership. */
public record ExitRequestCreate(
        @NotBlank(message = "Please give a reason")
        @Size(max = 500, message = "Reason must be at most 500 characters")
        String reason,

        @NotNull(message = "Last working date is required")
        @FutureOrPresent(message = "Last working date cannot be in the past")
        LocalDate lastWorkingDate) {
}
