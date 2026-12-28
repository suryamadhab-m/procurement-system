package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.BillableOrderResponse;
import com.vidzai.procurement.dto.DecisionNoteRequest;
import com.vidzai.procurement.dto.InvoiceCreate;
import com.vidzai.procurement.dto.InvoicePaymentRequest;
import com.vidzai.procurement.dto.InvoiceResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Invoices and Payments", description = "Supplier invoices; Finance checks, approves and records payment")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    // ----- supplier portal -----

    @GetMapping("/api/supplier/invoices")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "My invoices and their payment status")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> mine(@CurrentUser Long userId) {
        List<InvoiceResponse> list = invoiceService.myInvoices(userId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " invoice(s) found", list));
    }

    @GetMapping("/api/supplier/invoices/billable")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "Delivered orders I can still invoice, with the amount left")
    public ResponseEntity<ApiResponse<List<BillableOrderResponse>>> billable(@CurrentUser Long userId) {
        List<BillableOrderResponse> list = invoiceService.billableOrders(userId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " order(s) can be invoiced", list));
    }

    @PostMapping("/api/supplier/invoices")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "Submit an invoice for delivered goods")
    public ResponseEntity<ApiResponse<InvoiceResponse>> submit(
            @CurrentUser Long userId, @Valid @RequestBody InvoiceCreate body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Invoice submitted to Finance", invoiceService.submit(userId, body)));
    }

    // ----- Finance -----

    @GetMapping("/api/invoices")
    @PreAuthorize("hasAnyRole('FINANCE','ADMIN','PROCUREMENT_OFFICER')")
    @Operation(summary = "All invoices (optional status=SUBMITTED|APPROVED|REJECTED|PAID)")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> list(
            @CurrentUser Long userId, @RequestParam(value = "status", required = false) String status) {
        List<InvoiceResponse> list = invoiceService.list(userId, status);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " invoice(s) found", list));
    }

    @PostMapping("/api/invoices/{id}/approve")
    @PreAuthorize("hasAnyRole('FINANCE','ADMIN')")
    @Operation(summary = "Approve after matching PO, goods received and invoice")
    public ResponseEntity<ApiResponse<InvoiceResponse>> approve(
            @CurrentUser Long userId, @PathVariable("id") Long id,
            @Valid @RequestBody(required = false) DecisionNoteRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Invoice approved for payment",
                invoiceService.approve(userId, id, body == null ? null : body.note())));
    }

    @PostMapping("/api/invoices/{id}/reject")
    @PreAuthorize("hasAnyRole('FINANCE','ADMIN')")
    @Operation(summary = "Reject with a reason")
    public ResponseEntity<ApiResponse<InvoiceResponse>> reject(
            @CurrentUser Long userId, @PathVariable("id") Long id, @Valid @RequestBody DecisionNoteRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Invoice rejected",
                invoiceService.reject(userId, id, body.note())));
    }

    @PostMapping("/api/invoices/{id}/pay")
    @PreAuthorize("hasAnyRole('FINANCE','ADMIN')")
    @Operation(summary = "Record the payment (NEFT, RTGS, IMPS or CHEQUE, reference, date)")
    public ResponseEntity<ApiResponse<InvoiceResponse>> pay(
            @CurrentUser Long userId, @PathVariable("id") Long id, @Valid @RequestBody InvoicePaymentRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Payment recorded",
                invoiceService.pay(userId, id, body)));
    }
}
