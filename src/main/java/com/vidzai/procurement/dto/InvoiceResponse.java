package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.Invoice;
import com.vidzai.procurement.entity.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record InvoiceResponse(
        Long id,
        String invoiceNumber,
        Long poId,
        String poNumber,
        String supplierCode,
        String supplierName,
        LocalDate invoiceDate,
        BigDecimal amount,
        LocalDate dueDate,
        boolean overdue,
        String status,
        BigDecimal poTotal,
        BigDecimal receivedValue,
        String reviewNote,
        LocalDateTime reviewedAt,
        String paymentMethod,
        String paymentReference,
        LocalDate paidOn,
        LocalDateTime createdAt) {

    public static InvoiceResponse from(Invoice invoice, BigDecimal receivedValue) {
        boolean overdue = invoice.getStatus() != InvoiceStatus.PAID
                && invoice.getStatus() != InvoiceStatus.REJECTED
                && invoice.getDueDate().isBefore(LocalDate.now());
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                invoice.getPurchaseOrder().getId(),
                invoice.getPurchaseOrder().getPoNumber(),
                invoice.getSupplier().getSupplierCode(),
                invoice.getSupplier().getLegalName(),
                invoice.getInvoiceDate(),
                invoice.getAmount(),
                invoice.getDueDate(),
                overdue,
                invoice.getStatus().name(),
                invoice.getPurchaseOrder().getGrandTotal(),
                receivedValue,
                invoice.getReviewNote(),
                invoice.getReviewedAt(),
                invoice.getPaymentMethod() != null ? invoice.getPaymentMethod().name() : null,
                invoice.getPaymentReference(),
                invoice.getPaidOn(),
                invoice.getCreatedAt());
    }
}
