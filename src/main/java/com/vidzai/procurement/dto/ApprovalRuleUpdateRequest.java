package com.vidzai.procurement.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Admin changes one approval level: from which amount it applies, its deadline, and (level 3 only) on/off. */
public record ApprovalRuleUpdateRequest(
        @NotNull @DecimalMin(value = "0", message = "Amount cannot be negative") BigDecimal minAmount,
        @NotNull @Min(value = 1, message = "Deadline must be at least 1 hour") @Max(value = 720, message = "Deadline can be at most 720 hours (30 days)") Integer slaHours,
        @NotNull Boolean active) {
}
