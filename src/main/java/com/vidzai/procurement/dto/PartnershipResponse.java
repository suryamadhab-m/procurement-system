package com.vidzai.procurement.dto;

import java.util.List;

/** What the supplier sees on its Partnership page. */
public record PartnershipResponse(
        String supplierCode,
        String supplierName,
        String supplierStatus,
        long openOrders,
        boolean canRequestExit,
        List<SupplierExitResponse> requests) {
}
