package com.vidzai.procurement.entity;

public enum SupplierStatus {
    PENDING_VERIFICATION,
    ACTIVE,
    SUSPENDED,
    BLACKLISTED,
    INACTIVE      // partnership ended at the supplier's request (approved by Admin)
}
