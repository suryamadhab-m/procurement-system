package com.vidzai.procurement.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The whole journey of a request, from "created" to "supplier paid", for the timeline on the PR and PO pages.
 * state: DONE, CURRENT, UPCOMING, STOPPED (rejected / returned / cancelled) or SKIPPED (level not needed).
 */
public record JourneyResponse(
        Long requisitionId,
        String prNumber,
        Long purchaseOrderId,
        String poNumber,
        String currentLabel,
        List<Stage> stages) {

    public record Stage(
            String key,
            String label,
            String state,
            LocalDateTime at,
            String by,
            String note) {
    }
}
