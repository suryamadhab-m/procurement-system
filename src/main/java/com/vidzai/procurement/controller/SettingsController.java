package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.ApprovalRuleUpdateRequest;
import com.vidzai.procurement.dto.SettingsResponse;
import com.vidzai.procurement.dto.SettingsUpdateRequest;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.EscalationService;
import com.vidzai.procurement.service.SettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Settings", description = "Supplier scoring weights, approval levels and escalation")
public class SettingsController {

    private final SettingsService settingsService;
    private final EscalationService escalationService;

    public SettingsController(SettingsService settingsService, EscalationService escalationService) {
        this.settingsService = settingsService;
        this.escalationService = escalationService;
    }

    @GetMapping("/settings")
    @Operation(summary = "Current settings: weights, escalation on/off, approval levels")
    public ResponseEntity<ApiResponse<SettingsResponse>> get(@CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success("Settings loaded", settingsService.get(userId)));
    }

    @PutMapping("/settings")
    @Operation(summary = "Change supplier scoring weights (must add up to 100) and escalation on/off")
    public ResponseEntity<ApiResponse<SettingsResponse>> update(
            @CurrentUser Long userId, @Valid @RequestBody SettingsUpdateRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Settings saved", settingsService.update(userId, body)));
    }

    @PutMapping("/settings/approval-rules/{id}")
    @Operation(summary = "Change one approval level: starting amount, deadline (hours), level 3 on/off")
    public ResponseEntity<ApiResponse<SettingsResponse>> updateRule(
            @CurrentUser Long userId, @PathVariable("id") Long id, @Valid @RequestBody ApprovalRuleUpdateRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Approval level saved", settingsService.updateRule(userId, id, body)));
    }

    @PostMapping("/escalations/run")
    @Operation(summary = "Escalate overdue approvals now (normally runs every 15 minutes)")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> runEscalation(@CurrentUser Long userId) {
        int count = escalationService.runNow(userId);
        return ResponseEntity.ok(ApiResponse.success(count + " overdue approval(s) escalated", Map.of("escalated", count)));
    }
}
