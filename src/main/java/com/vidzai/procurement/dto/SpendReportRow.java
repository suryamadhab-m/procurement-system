package com.vidzai.procurement.dto;

import java.math.BigDecimal;

public record SpendReportRow(
        String key,
        long poCount,
        BigDecimal totalSpend,
        BigDecimal budgetAllocated,
        BigDecimal budgetUsedPercent) {
}
