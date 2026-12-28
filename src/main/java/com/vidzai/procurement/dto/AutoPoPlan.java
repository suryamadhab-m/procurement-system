package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.Supplier;

import java.math.BigDecimal;
import java.util.Map;

/**
 * What automatic supplier selection decided, used to build an automatic PO.
 *
 * @param supplier   the winning supplier (must be ACTIVE)
 * @param unitPrices catalog unit price per requisition item id
 * @param leadDays   delivery time in days (the slowest item)
 * @param score      the winner's score out of 100
 * @param note       why this supplier was chosen, shown on the PO
 */
public record AutoPoPlan(Supplier supplier,
                         Map<Long, BigDecimal> unitPrices,
                         int leadDays,
                         BigDecimal score,
                         String note) {
}