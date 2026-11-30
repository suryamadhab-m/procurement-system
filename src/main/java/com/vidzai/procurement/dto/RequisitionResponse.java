package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.PurchaseRequisition;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
public class RequisitionResponse {

    private final Long id;
    private final String prNumber;
    private final String title;
    private final String requesterName;
    private final String department;
    private final String category;
    private final String justification;
    private final String priority;
    private final String status;
    private final Integer currentApprovalLevel;
    private final BigDecimal totalAmount;
    private final String currency;
    private final LocalDate neededBy;
    private final LocalDateTime submittedAt;
    private final LocalDateTime createdAt;
    private final List<RequisitionItemResponse> items;

    private RequisitionResponse(PurchaseRequisition requisition) {
        this.id = requisition.getId();
        this.prNumber = requisition.getPrNumber();
        this.title = requisition.getTitle();
        this.requesterName = requisition.getRequester().getFullName();
        this.department = requisition.getDepartment().getCode();
        this.category = requisition.getCategory().getName();
        this.justification = requisition.getJustification();
        this.priority = requisition.getPriority().name();
        this.status = requisition.getStatus().name();
        this.currentApprovalLevel = requisition.getCurrentApprovalLevel();
        this.totalAmount = requisition.getTotalAmount();
        this.currency = requisition.getCurrency();
        this.neededBy = requisition.getNeededBy();
        this.submittedAt = requisition.getSubmittedAt();
        this.createdAt = requisition.getCreatedAt();
        this.items = requisition.getItems().stream().map(RequisitionItemResponse::from).toList();
    }

    public static RequisitionResponse from(PurchaseRequisition requisition) {
        return new RequisitionResponse(requisition);
    }
}
