package com.vidzai.procurement.dto;

/**
 * Numbers for the menu badges.
 *  - pendingApprovals:     approval steps waiting for this user
 *  - requisitionUpdates:   unread news about this user's requisitions (approved, returned, ...)
 *  - purchaseOrderUpdates: unread purchase-order news (auto PO, supplier accepted, dispatched, ...)
 *  - newSupplierOrders:    for a supplier, POs sent to them and not yet accepted
 */
public record SidebarCountsResponse(
        long pendingApprovals,
        long requisitionUpdates,
        long purchaseOrderUpdates,
        long newSupplierOrders) {
}
