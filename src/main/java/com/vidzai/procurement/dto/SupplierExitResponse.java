package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.SupplierExitRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SupplierExitResponse(
        Long id,
        Long supplierId,
        String supplierCode,
        String supplierName,
        String reason,
        LocalDate lastWorkingDate,
        String status,
        String decisionNote,
        LocalDateTime decidedAt,
        LocalDateTime createdAt,
        long openOrders) {

    public static SupplierExitResponse from(SupplierExitRequest request, long openOrders) {
        return new SupplierExitResponse(
                request.getId(),
                request.getSupplier().getId(),
                request.getSupplier().getSupplierCode(),
                request.getSupplier().getLegalName(),
                request.getReason(),
                request.getLastWorkingDate(),
                request.getStatus().name(),
                request.getDecisionNote(),
                request.getDecidedAt(),
                request.getCreatedAt(),
                openOrders);
    }
}
