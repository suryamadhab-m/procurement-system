package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** Procurement asks 2 to 5 suppliers to quote for an approved requisition by the due date. */
public record RfqCreate(
        @NotNull(message = "Choose the requisition") Long requisitionId,
        @NotNull @Size(min = 2, max = 5, message = "Invite 2 to 5 suppliers") List<Long> supplierIds,
        @NotNull(message = "Choose the last date for quotes") LocalDate dueDate,
        @Size(max = 500) String note) {
}
