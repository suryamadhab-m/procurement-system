package com.vidzai.procurement.entity;

/** Status of a supplier's request to end the partnership. Must match chk_exit_status in schema.sql. */
public enum ExitRequestStatus {
    PENDING,    // waiting for Admin
    APPROVED,   // supplier became INACTIVE
    REJECTED,   // Admin said no (with a note)
    WITHDRAWN   // supplier cancelled it
}
