package com.vidzai.procurement.entity;

/**
 * Status of a purchase order. Must match chk_po_status in schema.sql.
 * CREATED             = PO made from an approved requisition, not sent yet
 * SENT                = sent to the supplier
 * CONFIRMED           = supplier accepted the order ("Order accepted")
 * PROCESSING          = supplier is preparing the order (Milestone 4)
 * DISPATCHED          = supplier has shipped it (Milestone 4)
 * PARTIALLY_DELIVERED = some items received
 * DELIVERED           = all items received
 * CLOSED              = finished; budget moved from committed to consumed
 * CANCELLED           = stopped before delivery; requisition goes back to APPROVED
 */
public enum PoStatus {
    CREATED,
    SENT,
    CONFIRMED,
    PROCESSING,
    DISPATCHED,
    PARTIALLY_DELIVERED,
    DELIVERED,
    CLOSED,
    CANCELLED
}