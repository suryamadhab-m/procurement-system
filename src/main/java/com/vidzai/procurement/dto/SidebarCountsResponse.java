package com.vidzai.procurement.dto;

/**
 * Numbers for the menu badges.
 *  - pendingApprovals:          approval steps waiting for this user
 *  - requisitionUpdates:        unread news about this user's requisitions (approved, returned, ...)
 *  - purchaseOrderUpdates:      unread purchase-order news (auto PO, supplier accepted, dispatched, ...)
 *  - newSupplierOrders:         for a supplier, POs sent to them and not yet accepted
 *  - supplierDecisions:         for Admin, new suppliers to approve plus exit requests to decide
 *  - complaintsWaiting:         complaints this user must handle, or confirm after they were resolved
 *  - invoicesToProcess:         for Finance/Admin, invoices to check or to pay
 *  - unreadMessages:            PO chat messages from the other side not read yet
 *  - quoteRequests:             supplier: quotation requests not answered; Procurement/Admin: open RFQs with quotes in
 */
public record SidebarCountsResponse(
        long pendingApprovals,
        long requisitionUpdates,
        long purchaseOrderUpdates,
        long newSupplierOrders,
        long supplierDecisions,
        long complaintsWaiting,
        long invoicesToProcess,
        long unreadMessages,
        long quoteRequests) {
}
