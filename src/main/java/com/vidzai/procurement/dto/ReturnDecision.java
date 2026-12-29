package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Supplier's answer to a return. decision: ACCEPT (with resolution REPLACEMENT or CREDIT_NOTE) or DISPUTE (note needed).
 */
public record ReturnDecision(
        @NotBlank(message = "Choose accept or dispute") String decision,
        String resolution,
        @Size(max = 500) String note) {
}
