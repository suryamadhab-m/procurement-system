package com.vidzai.procurement.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record DashboardSummaryResponse(
        String fiscalYear,
        Map<String, Long> requisitionsByStatus,
        long myPendingApprovals,
        long dueSoon,
        Map<String, Long> purchaseOrdersByStatus,
        BigDecimal spendThisYear,
        BigDecimal budgetUsedPercent,
        BigDecimal budgetAvailable,
        List<DashboardSpendRow> spendByDepartment,
        List<DashboardSupplierSpendRow> topSuppliers,
        List<DashboardPurchaseOrderRow> recentPurchaseOrders,
        DashboardPurchaseOrderRow nextDeliveryDue) {
}
