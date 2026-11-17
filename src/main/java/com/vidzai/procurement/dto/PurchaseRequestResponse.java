package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.PurchaseRequest;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** What the API returns for one purchase request. */
@Getter
public class PurchaseRequestResponse {

    private final Long requestId;
    private final String requesterName;
    private final String department;
    private final String itemName;
    private final String category;
    private final Integer quantity;
    private final BigDecimal estimatedPrice;
    private final BigDecimal totalEstimatedCost;
    private final String justification;
    private final String status;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    private PurchaseRequestResponse(PurchaseRequest request) {
        this.requestId = request.getRequestId();
        this.requesterName = request.getRequesterName();
        this.department = request.getDepartment();
        this.itemName = request.getItemName();
        this.category = request.getCategory();
        this.quantity = request.getQuantity();
        this.estimatedPrice = request.getEstimatedPrice();
        this.totalEstimatedCost = request.getTotalEstimatedCost();
        this.justification = request.getJustification();
        this.status = request.getStatus().name();
        this.createdAt = request.getCreatedAt();
        this.updatedAt = request.getUpdatedAt();
    }

    /** Converts an entity into a response object. */
    public static PurchaseRequestResponse from(PurchaseRequest request) {
        return new PurchaseRequestResponse(request);
    }
}
