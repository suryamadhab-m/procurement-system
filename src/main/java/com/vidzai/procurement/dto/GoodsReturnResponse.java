package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.GoodsReturn;
import com.vidzai.procurement.entity.PoItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** value = quantity × unit price + GST. holdsValue = this return currently reduces what the supplier can invoice. */
public record GoodsReturnResponse(
        Long id,
        String returnNumber,
        Long poId,
        String poNumber,
        Long poItemId,
        String itemName,
        String unit,
        BigDecimal quantity,
        BigDecimal value,
        String reason,
        String details,
        String status,
        String resolution,
        String supplierNote,
        String closingNote,
        String raisedBy,
        boolean holdsValue,
        LocalDateTime createdAt,
        LocalDateTime respondedAt,
        LocalDateTime closedAt) {

    public static GoodsReturnResponse from(GoodsReturn r) {
        PoItem item = r.getItem();
        BigDecimal tax = item.getTaxPercent() == null ? BigDecimal.ZERO : item.getTaxPercent();
        BigDecimal net = r.getQuantity().multiply(item.getUnitPrice());
        BigDecimal value = net.add(net.multiply(tax).divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP))
                .setScale(2, RoundingMode.HALF_UP);
        return new GoodsReturnResponse(r.getId(), r.getReturnNumber(), r.getPurchaseOrder().getId(),
                r.getPurchaseOrder().getPoNumber(), item.getId(), item.getItemName(), item.getUnit(), r.getQuantity(),
                value, r.getReason().name(), r.getDetails(), r.getStatus().name(),
                r.getResolution() == null ? null : r.getResolution().name(), r.getSupplierNote(), r.getClosingNote(),
                r.getRaisedBy().getFullName(), r.holdsValue(), r.getCreatedAt(), r.getRespondedAt(), r.getClosedAt());
    }
}
