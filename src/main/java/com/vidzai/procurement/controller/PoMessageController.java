package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.PoMessageCreate;
import com.vidzai.procurement.dto.PoMessageResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.PoMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/po-messages/{poId}")
@PreAuthorize("hasAnyRole('PROCUREMENT_OFFICER','ADMIN','SUPPLIER')")
@Tag(name = "PO Chat", description = "Messages between the procurement team and the supplier on a purchase order")
public class PoMessageController {

    private final PoMessageService messageService;

    public PoMessageController(PoMessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    @Operation(summary = "Messages on this PO, oldest first (marks the other side's messages as read)")
    public ResponseEntity<ApiResponse<List<PoMessageResponse>>> thread(
            @CurrentUser Long userId, @PathVariable("poId") Long poId) {
        List<PoMessageResponse> list = messageService.thread(userId, poId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " message(s)", list));
    }

    @PostMapping
    @Operation(summary = "Send a message on this PO")
    public ResponseEntity<ApiResponse<PoMessageResponse>> send(
            @CurrentUser Long userId, @PathVariable("poId") Long poId, @Valid @RequestBody PoMessageCreate body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Message sent", messageService.send(userId, poId, body.body())));
    }
}
