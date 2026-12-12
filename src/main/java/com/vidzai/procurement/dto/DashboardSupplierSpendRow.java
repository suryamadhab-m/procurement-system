package com.vidzai.procurement.dto;

import java.math.BigDecimal;

public record DashboardSupplierSpendRow(
        String supplierCode,
        String supplierName,
        long poCount,
        BigDecimal totalSpend) {
}
