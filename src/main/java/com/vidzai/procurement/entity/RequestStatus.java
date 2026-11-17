package com.vidzai.procurement.entity;

/** Lifecycle of a purchase request. Every new request starts as PENDING. */
public enum RequestStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
}
