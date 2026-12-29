package com.vidzai.procurement.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A supplier's track record. rating and the evaluation averages are out of 5 (null = not evaluated yet);
 * onTimePercent comes from the evaluations; lateDeliveries / averageDelayDays compare the delivery date
 * with the expected date on each delivered order.
 */
public record SupplierScorecardResponse(
        Long supplierId,
        String supplierCode,
        String supplierName,
        String status,
        BigDecimal rating,
        Integer onTimePercent,
        BigDecimal qualityAverage,
        BigDecimal priceAverage,
        int evaluations,
        int ordersTotal,
        int ordersDelivered,
        int ordersOpen,
        int lateDeliveries,
        BigDecimal averageDelayDays,
        long complaints,
        BigDecimal reviewRating,
        boolean underReview,
        List<Evaluation> recentEvaluations) {

    public record Evaluation(
            String poNumber,
            LocalDate evaluatedOn,
            int onTime,
            int quality,
            int price,
            BigDecimal overall,
            String remarks) {
    }
}
