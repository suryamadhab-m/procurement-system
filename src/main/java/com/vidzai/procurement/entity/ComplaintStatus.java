package com.vidzai.procurement.entity;

/** OPEN → IN_PROGRESS → RESOLVED → CLOSED (or back to OPEN if the person who raised it reopens). */
public enum ComplaintStatus {
    OPEN,
    IN_PROGRESS,
    RESOLVED,
    CLOSED
}
