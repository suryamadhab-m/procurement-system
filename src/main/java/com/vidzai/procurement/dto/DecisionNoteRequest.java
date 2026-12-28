package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Size;

/** Optional note from the person deciding (Admin on exit requests, Finance on invoices). */
public record DecisionNoteRequest(
        @Size(max = 500, message = "Note must be at most 500 characters")
        String note) {
}
