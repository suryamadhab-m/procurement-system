package com.vidzai.procurement.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** An RFQ as the invited supplier sees it: the items and only its own prices (quotes are sealed). */
public record SupplierQuoteResponse(
        Long quoteId,
        String rfqNumber,
        String title,
        String note,
        LocalDate dueDate,
        String rfqStatus,
        String status,
        boolean canQuote,
        Integer deliveryDays,
        String quoteNote,
        BigDecimal totalAmount,
        LocalDateTime submittedAt,
        Long poId,
        List<Item> items) {

    public record Item(Long id, String itemName, String specification, BigDecimal quantity, String unit,
                       BigDecimal myPrice) {
    }
}
