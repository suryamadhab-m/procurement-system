package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.ApprovalStepResponse;
import com.vidzai.procurement.dto.DecisionRequest;
import com.vidzai.procurement.dto.PendingApprovalResponse;
import com.vidzai.procurement.service.ApprovalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints approvers use. All approval rules live in ApprovalEngineService:
 * 403 wrong role / not assigned / own requisition, 404 unknown step, 409 step not PENDING,
 * 400 missing comments on reject or return.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Approvals", description = "Approver queue, approve / reject / return, approval history")
public class ApprovalController {

    private final ApprovalService approvalService;

    public ApprovalController(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    @GetMapping("/approvals/pending")
    @Operation(summary = "My approval queue (uses X-User-Id): PENDING steps I can act on, oldest deadline first")
    public ResponseEntity<ApiResponse<List<PendingApprovalResponse>>> pending(@RequestHeader("X-User-Id") Long userId) {
        List<PendingApprovalResponse> list = approvalService.pendingFor(userId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " pending approval(s)", list));
    }

    @PostMapping("/approvals/{stepId}/approve")
    @Operation(summary = "Approve a PENDING step; moves to the next level or finishes as APPROVED (comments optional)")
    public ResponseEntity<ApiResponse<ApprovalStepResponse>> approve(@RequestHeader("X-User-Id") Long userId,
                                                                     @PathVariable("stepId") Long stepId,
                                                                     @Valid @RequestBody(required = false) DecisionRequest body) {
        ApprovalStepResponse result = approvalService.approve(stepId, userId, commentsOf(body));
        return ResponseEntity.ok(ApiResponse.success(
                "Level " + result.getApprovalLevel() + " approved. Requisition is now " + result.getRequisitionStatus(), result));
    }

    @PostMapping("/approvals/{stepId}/reject")
    @Operation(summary = "Reject a PENDING step; the requisition becomes REJECTED (comments required)")
    public ResponseEntity<ApiResponse<ApprovalStepResponse>> reject(@RequestHeader("X-User-Id") Long userId,
                                                                    @PathVariable("stepId") Long stepId,
                                                                    @Valid @RequestBody(required = false) DecisionRequest body) {
        ApprovalStepResponse result = approvalService.reject(stepId, userId, commentsOf(body));
        return ResponseEntity.ok(ApiResponse.success("Requisition " + result.getPrNumber() + " rejected", result));
    }

    @PostMapping("/approvals/{stepId}/return")
    @Operation(summary = "Return a PENDING step to the requester for changes (comments required)")
    public ResponseEntity<ApiResponse<ApprovalStepResponse>> returnForChanges(@RequestHeader("X-User-Id") Long userId,
                                                                              @PathVariable("stepId") Long stepId,
                                                                              @Valid @RequestBody(required = false) DecisionRequest body) {
        ApprovalStepResponse result = approvalService.returnForChanges(stepId, userId, commentsOf(body));
        return ResponseEntity.ok(ApiResponse.success("Requisition " + result.getPrNumber() + " returned for changes", result));
    }

    @GetMapping("/requisitions/{id}/approval-history")
    @Operation(summary = "All approval levels of a requisition (L1, L2, L3) with who acted, when and comments")
    public ResponseEntity<ApiResponse<List<ApprovalStepResponse>>> history(@PathVariable("id") Long requisitionId) {
        List<ApprovalStepResponse> list = approvalService.history(requisitionId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " approval level(s)", list));
    }

    private String commentsOf(DecisionRequest body) {
        return body == null ? null : body.getComments();
    }
}