package com.vidzai.procurement.event;

/** Published when a PO is sent to the supplier. The supplier email listens to it. */
public record PoSentEvent(Long purchaseOrderId) {
}