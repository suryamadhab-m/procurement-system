package com.vidzai.procurement.entity;

/** How Finance paid the supplier. The app only records the payment; the bank transfer happens outside. */
public enum PaymentMethod {
    NEFT,
    RTGS,
    IMPS,
    CHEQUE
}
