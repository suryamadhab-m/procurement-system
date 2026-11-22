package com.vidzai.procurement.entity;

/** Lifecycle of a purchase requisition. Must match chk_pr_status in schema.sql. */
public enum RequisitionStatus {
    DRAFT,
    SUBMITTED,
    PENDING_MANAGER,
    PENDING_PROCUREMENT,
    PENDING_FINANCE,
    APPROVED,
    REJECTED,
    RETURNED,
    CANCELLED,
    CONVERTED_TO_PO
}