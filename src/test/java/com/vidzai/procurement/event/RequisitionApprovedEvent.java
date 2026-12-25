package com.vidzai.procurement.event;

/** Published when a requisition gets its final approval. The automatic PO listens to it. */
public record RequisitionApprovedEvent(Long requisitionId, Long approverId) {
}