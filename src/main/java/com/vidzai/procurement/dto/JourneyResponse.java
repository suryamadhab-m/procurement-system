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
        List<Stage> stages,
        Delivery delivery) {

    /**
     * Delivery receipt for the requester, once goods have arrived (null before that). No prices.
     * returned = quantity sent back to the supplier at inspection (not counting disputes settled in its favour).
     */
    public record Delivery(
            String poNumber,
            String supplierName,
            LocalDateTime deliveredAt,
            boolean complete,
            String deliveryAddress,
            String trackingReference,
            List<Item> items) {

        public record Item(String itemName, String unit, java.math.BigDecimal ordered,
                           java.math.BigDecimal received, java.math.BigDecimal returned) {
        }
    }

    public record Stage(
            String key,
            String label,
            String state,
            LocalDateTime at,
            String by,
            String note) {
    }
}
