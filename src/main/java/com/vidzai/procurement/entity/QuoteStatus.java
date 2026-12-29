package com.vidzai.procurement.entity;

/** Must match chk_quote_status in schema.sql. */
public enum QuoteStatus {
    INVITED,
    SUBMITTED,
    DECLINED,
    AWARDED,
    LOST
}
