package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.AuditLogResponse;
import com.vidzai.procurement.service.AuditQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
@Tag(name = "Audit Log", description = "Who did what and when (ADMIN and FINANCE only)")
public class AuditLogController {

    private final AuditQueryService auditQueryService;

    public AuditLogController(AuditQueryService auditQueryService) {
        this.auditQueryService = auditQueryService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('FINANCE','ADMIN')")
    @Operation(summary = "History of one record, newest first. Example: entityType=REQUISITION&entityId=1")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> history(
            @CurrentUser Long userId,
            @RequestParam("entityType") String entityType,
            @RequestParam("entityId") Long entityId) {
        List<AuditLogResponse> rows = auditQueryService.history(entityType, entityId, userId);
        return ResponseEntity.ok(ApiResponse.success(rows.size() + " audit entr(ies) found", rows));
    }
}