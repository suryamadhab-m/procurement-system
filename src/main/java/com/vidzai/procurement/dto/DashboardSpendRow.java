package com.vidzai.procurement.dto;

import java.math.BigDecimal;

public record DashboardSpendRow(String key, long poCount, BigDecimal totalSpend) {
}
