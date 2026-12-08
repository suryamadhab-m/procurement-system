package com.vidzai.procurement.dto;

import java.util.List;

public record BudgetUtilizationReportResponse(String fiscalYear, List<BudgetUtilizationReportRow> rows) {
}
