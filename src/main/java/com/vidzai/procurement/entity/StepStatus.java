package com.vidzai.procurement.entity;

/**
 * Status of one approval level for one requisition. Must match chk_step_status in schema.sql.
 * WAITING  = a later level, not its turn yet
 * PENDING  = waiting for this approver now
 * SKIPPED  = level not needed (e.g. Finance below 1 lakh) or closed early
 */
public enum StepStatus {
    WAITING,
    PENDING,
    APPROVED,
    REJECTED,
    RETURNED,
    ESCALATED,
    SKIPPED
}