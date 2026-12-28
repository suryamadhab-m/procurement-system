package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.Complaint;

import java.time.LocalDateTime;

public record ComplaintResponse(
        Long id,
        String complaintNumber,
        String category,
        String handlerRole,
        String subject,
        String description,
        String status,
        Long raisedById,
        String raisedByName,
        boolean fromSupplier,
        Long poId,
        String poNumber,
        String supplierName,
        String resolution,
        String resolvedByName,
        LocalDateTime resolvedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static ComplaintResponse from(Complaint c) {
        return new ComplaintResponse(
                c.getId(),
                c.getComplaintNumber(),
                c.getCategory().name(),
                c.getHandlerRole(),
                c.getSubject(),
                c.getDescription(),
                c.getStatus().name(),
                c.getRaisedBy().getId(),
                c.getRaisedBy().getFullName(),
                c.isFromSupplier(),
                c.getPurchaseOrder() != null ? c.getPurchaseOrder().getId() : null,
                c.getPurchaseOrder() != null ? c.getPurchaseOrder().getPoNumber() : null,
                c.getSupplier() != null ? c.getSupplier().getLegalName() : null,
                c.getResolution(),
                c.getResolvedBy() != null ? c.getResolvedBy().getFullName() : null,
                c.getResolvedAt(),
                c.getCreatedAt(),
                c.getUpdatedAt());
    }
}
