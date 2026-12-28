package com.vidzai.procurement.entity;

/**
 * What a complaint is about, and which team resolves it. Must match chk_complaint_category in schema.sql.
 * Delivery, quality and supplier conduct go to Procurement; payment to Finance; portal and other to Admin.
 */
public enum ComplaintCategory {
    DELIVERY("PROCUREMENT_OFFICER"),
    QUALITY("PROCUREMENT_OFFICER"),
    SUPPLIER_CONDUCT("PROCUREMENT_OFFICER"),
    PAYMENT("FINANCE"),
    PORTAL_ISSUE("ADMIN"),
    OTHER("ADMIN");

    private final String handlerRole;

    ComplaintCategory(String handlerRole) {
        this.handlerRole = handlerRole;
    }

    public String handlerRole() {
        return handlerRole;
    }
}
