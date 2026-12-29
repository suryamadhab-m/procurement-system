package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** "I'm away from startDate to endDate; toUserId approves for me." */
public record DelegationCreate(
        @NotNull(message = "Choose a colleague") Long toUserId,
        @NotNull(message = "Start date is required") LocalDate startDate,
        @NotNull(message = "End date is required") LocalDate endDate,
        @Size(max = 200, message = "Reason must be at most 200 characters") String reason) {
}
