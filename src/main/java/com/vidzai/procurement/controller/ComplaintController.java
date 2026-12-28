package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.ComplaintCreate;
import com.vidzai.procurement.dto.ComplaintResolveRequest;
import com.vidzai.procurement.dto.ComplaintResponse;
import com.vidzai.procurement.security.CurrentUser;
import com.vidzai.procurement.service.ComplaintService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Complaint box: every signed-in user (staff and suppliers). Access rules are in ComplaintService. */
@RestController
@RequestMapping("/api/complaints")
@Tag(name = "Complaints", description = "Raise, handle and close complaints")
public class ComplaintController {

    private final ComplaintService complaintService;

    public ComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @PostMapping
    @Operation(summary = "Raise a complaint (category decides the team: Procurement, Finance or Admin)")
    public ResponseEntity<ApiResponse<ComplaintResponse>> create(
            @CurrentUser Long userId, @Valid @RequestBody ComplaintCreate body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Complaint raised", complaintService.create(userId, body)));
    }

    @GetMapping
    @Operation(summary = "Complaints I raised plus those my team handles (Admin: all)")
    public ResponseEntity<ApiResponse<List<ComplaintResponse>>> list(@CurrentUser Long userId) {
        List<ComplaintResponse> list = complaintService.list(userId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " complaint(s) found", list));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One complaint (404 if you may not see it)")
    public ResponseEntity<ApiResponse<ComplaintResponse>> get(@CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Complaint found", complaintService.get(userId, id)));
    }

    @PostMapping("/{id}/start")
    @Operation(summary = "Handler starts working on it (OPEN → IN_PROGRESS)")
    public ResponseEntity<ApiResponse<ComplaintResponse>> start(@CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Complaint in progress", complaintService.start(userId, id)));
    }

    @PostMapping("/{id}/resolve")
    @Operation(summary = "Handler writes the resolution (→ RESOLVED)")
    public ResponseEntity<ApiResponse<ComplaintResponse>> resolve(
            @CurrentUser Long userId, @PathVariable("id") Long id, @Valid @RequestBody ComplaintResolveRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Complaint resolved",
                complaintService.resolve(userId, id, body.resolution())));
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "The person who raised it confirms (RESOLVED → CLOSED)")
    public ResponseEntity<ApiResponse<ComplaintResponse>> close(@CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Complaint closed", complaintService.close(userId, id)));
    }

    @PostMapping("/{id}/reopen")
    @Operation(summary = "The person who raised it reopens it (RESOLVED → OPEN)")
    public ResponseEntity<ApiResponse<ComplaintResponse>> reopen(@CurrentUser Long userId, @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Complaint reopened", complaintService.reopen(userId, id)));
    }
}
