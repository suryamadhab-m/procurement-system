package com.vidzai.procurement.dto;

import java.math.BigDecimal;

public record BudgetUtilizationReportRow(
        String departmentCode,
        String departmentName,
        BigDecimal allocatedAmount,
        BigDecimal committedAmount,
        BigDecimal consumedAmount,
        BigDecimal availableAmount,
        BigDecimal utilizedAmount,
        BigDecimal utilizationPercent) {
}
