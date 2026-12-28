package com.vidzai.procurement.entity;

/** SUBMITTED (by supplier) → APPROVED (Finance checked it) → PAID; or REJECTED. Must match chk_invoice_status. */
public enum InvoiceStatus {
    SUBMITTED,
    APPROVED,
    REJECTED,
    PAID
}
