package com.vidzai.procurement.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SpendReportResponse(
        String groupBy,
        LocalDate from,
        LocalDate to,
        String currency,
        BigDecimal totalSpend,
        List<SpendReportRow> rows) {
}
