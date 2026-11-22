package com.vidzai.procurement.entity;

/** Urgency of a requisition. Must match chk_pr_priority in schema.sql. */
public enum Priority {
    LOW,
    MEDIUM,
    HIGH,
    URGENT
}