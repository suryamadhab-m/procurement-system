package com.vidzai.procurement.dto;

import java.math.BigDecimal;

/** A delivered order the supplier can still invoice, and how much is left to bill. */
public record BillableOrderResponse(
        Long poId,
        String poNumber,
        String status,
        BigDecimal poTotal,
        BigDecimal receivedValue,
        BigDecimal invoiced,
        BigDecimal remaining) {
}
