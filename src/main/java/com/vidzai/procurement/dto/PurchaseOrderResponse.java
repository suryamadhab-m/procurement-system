package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.PurchaseOrder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/*
 * Build this inside a @Transactional service method:
 * requisition, supplier, createdBy and items are lazy.
 */
@Getter
public class PurchaseOrderResponse {

    private final Long id;
    private final String poNumber;
    private final Long requisitionId;
    private final String prNumber;
    private final Long supplierId;
    private final String supplierCode;
    private final String supplierName;
    private final String createdByName;
    private final String status;
    private final LocalDate orderDate;
    private final LocalDate expectedDeliveryDate;
    private final String paymentTerms;
    private final String deliveryAddress;
    private final BigDecimal subTotal;
    private final BigDecimal taxAmount;
    private final BigDecimal grandTotal;
    private final String currency;
    private final LocalDateTime supplierConfirmedAt;
    private final LocalDateTime deliveredAt;
    private final LocalDateTime createdAt;
    private final List<PoItemResponse> items;

    private PurchaseOrderResponse(PurchaseOrder po) {
        this.id = po.getId();
        this.poNumber = po.getPoNumber();
        this.requisitionId = po.getRequisition().getId();
        this.prNumber = po.getRequisition().getPrNumber();
        this.supplierId = po.getSupplier().getId();
        this.supplierCode = po.getSupplier().getSupplierCode();
        this.supplierName = po.getSupplier().getLegalName();
        this.createdByName = po.getCreatedBy().getFullName();
        this.status = po.getStatus().name();
        this.orderDate = po.getOrderDate();
        this.expectedDeliveryDate = po.getExpectedDeliveryDate();
        this.paymentTerms = po.getPaymentTerms();
        this.deliveryAddress = po.getDeliveryAddress();
        this.subTotal = po.getSubTotal();
        this.taxAmount = po.getTaxAmount();
        this.grandTotal = po.getGrandTotal();
        this.currency = po.getCurrency();
        this.supplierConfirmedAt = po.getSupplierConfirmedAt();
        this.deliveredAt = po.getDeliveredAt();
        this.createdAt = po.getCreatedAt();
        this.items = po.getItems().stream().map(PoItemResponse::from).toList();
    }

    public static PurchaseOrderResponse from(PurchaseOrder po) {
        return new PurchaseOrderResponse(po);
    }
}