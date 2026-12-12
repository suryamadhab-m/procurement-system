package com.vidzai.procurement.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DashboardPurchaseOrderRow(
        Long id,
        String poNumber,
        String prNumber,
        String supplierName,
        String status,
        BigDecimal grandTotal,
        LocalDate orderDate,
        LocalDate expectedDeliveryDate) {
}
