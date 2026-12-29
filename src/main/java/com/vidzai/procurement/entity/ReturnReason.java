package com.vidzai.procurement.entity;

/** Goods return (inspection after delivery). Must match the CHECK in schema.sql (goods_returns). */
public enum ReturnReason {
    DAMAGED,
    WRONG_ITEM,
    QUALITY_ISSUE,
    EXPIRED,
    OTHER
}
