package com.vidzai.procurement.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SupplierPerformanceReportRow(
        String supplierCode,
        String supplierName,
        long evaluationCount,
        BigDecimal averageOnTimeScore,
        BigDecimal averageQualityScore,
        BigDecimal averagePriceScore,
        BigDecimal averageOverallScore,
        LocalDateTime latestEvaluationAt) {
}
