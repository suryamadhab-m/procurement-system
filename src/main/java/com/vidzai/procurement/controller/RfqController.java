package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.DecisionNoteRequest;
import com.vidzai.procurement.dto.QuoteSubmit;
import com.vidzai.procurement.dto.RfqCreate;
import com.vidzai.procurement.dto.RfqResponse;
import com.vidzai.procurement.dto.SupplierQuoteResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.RfqService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "RFQ / Quotations", description = "Ask several suppliers for prices and award the best quote")
public class RfqController {

    private final RfqService rfqService;

    public RfqController(RfqService rfqService) {
        this.rfqService = rfqService;
    }

    @GetMapping("/api/rfqs")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','FINANCE','ADMIN')")
    @Operation(summary = "All RFQs, newest first, with the quotes side by side")
    public ResponseEntity<ApiResponse<List<RfqResponse>>> list(@CurrentUser Long userId) {
        List<RfqResponse> list = rfqService.list(userId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " RFQ(s)", list));
    }

    @GetMapping("/api/rfqs/{id}")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','FINANCE','ADMIN')")
    @Operation(summary = "One RFQ with the quote comparison")
    public ResponseEntity<ApiResponse<RfqResponse>> get(@CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("RFQ loaded", rfqService.get(userId, id)));
    }

    @PostMapping("/api/rfqs")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Request quotations from 2–5 suppliers for an approved requisition")
    public ResponseEntity<ApiResponse<RfqResponse>> create(@CurrentUser Long userId, @Valid @RequestBody RfqCreate body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Quotations requested", rfqService.create(userId, body)));
    }

    @PostMapping("/api/rfqs/{id}/award/{quoteId}")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Award a quote: the PO is created with its prices and sent to that supplier")
    public ResponseEntity<ApiResponse<RfqResponse>> award(@CurrentUser Long userId, @PathVariable("id") Long id,
                                                          @PathVariable("quoteId") Long quoteId) {
        return ResponseEntity.ok(ApiResponse.success("Quote awarded and PO sent", rfqService.award(userId, id, quoteId)));
    }

    @PostMapping("/api/rfqs/{id}/cancel")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Cancel an open RFQ")
    public ResponseEntity<ApiResponse<RfqResponse>> cancel(@CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("RFQ cancelled", rfqService.cancel(userId, id)));
    }

    @GetMapping("/api/supplier/quotes")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "My quotation requests (supplier)")
    public ResponseEntity<ApiResponse<List<SupplierQuoteResponse>>> myQuotes(@CurrentUser Long userId) {
        List<SupplierQuoteResponse> list = rfqService.myQuotes(userId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " request(s)", list));
    }

    @PostMapping("/api/supplier/quotes/{id}")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "Submit or revise my quotation")
    public ResponseEntity<ApiResponse<SupplierQuoteResponse>> submit(@CurrentUser Long userId, @PathVariable("id") Long id,
                                                                     @Valid @RequestBody QuoteSubmit body) {
        return ResponseEntity.ok(ApiResponse.success("Quotation sent", rfqService.submit(userId, id, body)));
    }

    @PostMapping("/api/supplier/quotes/{id}/decline")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "Decline to quote")
    public ResponseEntity<ApiResponse<SupplierQuoteResponse>> decline(@CurrentUser Long userId, @PathVariable("id") Long id,
                                                                      @RequestBody(required = false) DecisionNoteRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Declined", rfqService.decline(userId, id, body == null ? null : body.note())));
    }
}
