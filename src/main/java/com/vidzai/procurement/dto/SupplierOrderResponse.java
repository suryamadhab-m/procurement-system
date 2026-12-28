package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.PurchaseOrder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
public class SupplierOrderResponse {

    private final Long id;
    private final String poNumber;
    private final String status;
    private final LocalDate orderDate;
    private final LocalDate expectedDeliveryDate;
    private final String paymentTerms;
    private final String deliveryAddress;
    private final BigDecimal subTotal;
    private final BigDecimal taxAmount;
    private final BigDecimal grandTotal;
    private final String currency;
    private final LocalDateTime dispatchedAt;
    private final String trackingReference;
    private final LocalDateTime deliveredAt;
    private final List<PoItemResponse> items;

    private SupplierOrderResponse(PurchaseOrder order) {
        this.id = order.getId();
        this.poNumber = order.getPoNumber();
        this.status = order.getStatus().name();
        this.orderDate = order.getOrderDate();
        this.expectedDeliveryDate = order.getExpectedDeliveryDate();
        this.paymentTerms = order.getPaymentTerms();
        this.deliveryAddress = order.getDeliveryAddress();
        this.subTotal = order.getSubTotal();
        this.taxAmount = order.getTaxAmount();
        this.grandTotal = order.getGrandTotal();
        this.currency = order.getCurrency();
        this.dispatchedAt = order.getDispatchedAt();
        this.trackingReference = order.getTrackingReference();
        this.deliveredAt = order.getDeliveredAt();
        this.items = order.getItems().stream().map(PoItemResponse::from).toList();
    }

    public static SupplierOrderResponse from(PurchaseOrder order) {
        return new SupplierOrderResponse(order);
    }
}
