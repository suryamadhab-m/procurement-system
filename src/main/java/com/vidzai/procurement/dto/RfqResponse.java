package com.vidzai.procurement.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * An RFQ for the procurement team, with every supplier's quote side by side.
 * prices: requisition item id → quoted unit price (before GST). totalAmount includes 18% GST.
 * lowest / fastest mark the cheapest and the quickest submitted quote.
 */
public record RfqResponse(
        Long id,
        String rfqNumber,
        Long requisitionId,
        String prNumber,
        String title,
        String department,
        String note,
        LocalDate dueDate,
        String status,
        String createdBy,
        LocalDateTime createdAt,
        Long poId,
        String poNumber,
        int invited,
        int submitted,
        List<Item> items,
        List<Quote> quotes) {

    public record Item(Long id, String itemName, String specification, BigDecimal quantity, String unit,
                       BigDecimal estimatedUnitPrice) {
    }

    public record Quote(Long id, Long supplierId, String supplierCode, String supplierName, BigDecimal rating,
                        String status, Integer deliveryDays, String note, BigDecimal totalAmount,
                        LocalDateTime submittedAt, Map<Long, BigDecimal> prices, boolean lowest, boolean fastest) {
    }
}
