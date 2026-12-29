package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.DecisionNoteRequest;
import com.vidzai.procurement.dto.GoodsReturnResponse;
import com.vidzai.procurement.dto.ReturnCreate;
import com.vidzai.procurement.dto.ReturnDecision;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.GoodsReturnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Inspection & Returns", description = "Goods rejected after delivery and sent back to the supplier")
public class GoodsReturnController {

    private final GoodsReturnService returnService;

    public GoodsReturnController(GoodsReturnService returnService) {
        this.returnService = returnService;
    }

    @GetMapping("/api/returns/po/{poId}")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','FINANCE','ADMIN')")
    @Operation(summary = "Returns on a purchase order")
    public ResponseEntity<ApiResponse<List<GoodsReturnResponse>>> forPo(@CurrentUser Long userId, @PathVariable("poId") Long poId) {
        List<GoodsReturnResponse> list = returnService.forPo(userId, poId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " return(s)", list));
    }

    @PostMapping("/api/returns/po/{poId}")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Reject goods at inspection and return them to the supplier")
    public ResponseEntity<ApiResponse<GoodsReturnResponse>> raise(@CurrentUser Long userId, @PathVariable("poId") Long poId,
                                                                  @Valid @RequestBody ReturnCreate body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Return raised", returnService.raise(userId, poId, body)));
    }

    @PostMapping("/api/returns/{id}/close")
    @PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN')")
    @Operation(summary = "Close a settled return (replacement received, credit note noted or dispute decided)")
    public ResponseEntity<ApiResponse<GoodsReturnResponse>> close(@CurrentUser Long userId, @PathVariable("id") Long id,
                                                                  @RequestBody(required = false) DecisionNoteRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Return closed",
                returnService.close(userId, id, body == null ? null : body.note())));
    }

    @GetMapping("/api/supplier/returns/po/{poId}")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "Returns on one of my orders (supplier)")
    public ResponseEntity<ApiResponse<List<GoodsReturnResponse>>> forSupplier(@CurrentUser Long userId, @PathVariable("poId") Long poId) {
        List<GoodsReturnResponse> list = returnService.forSupplierOrder(userId, poId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " return(s)", list));
    }

    @PostMapping("/api/supplier/returns/{id}/respond")
    @PreAuthorize("hasRole('SUPPLIER')")
    @Operation(summary = "Accept a return (replacement or credit note) or dispute it")
    public ResponseEntity<ApiResponse<GoodsReturnResponse>> respond(@CurrentUser Long userId, @PathVariable("id") Long id,
                                                                    @Valid @RequestBody ReturnDecision body) {
        return ResponseEntity.ok(ApiResponse.success("Answer sent", returnService.respond(userId, id, body)));
    }
}
