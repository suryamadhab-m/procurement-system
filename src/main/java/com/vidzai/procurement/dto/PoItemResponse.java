package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.PoItem;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
public class PoItemResponse {

    private final Long id;
    private final String itemName;
    private final BigDecimal quantity;
    private final String unit;
    private final BigDecimal unitPrice;
    private final BigDecimal taxPercent;
    private final BigDecimal lineTotal;
    private final BigDecimal receivedQuantity;

    private PoItemResponse(PoItem item) {
        this.id = item.getId();
        this.itemName = item.getItemName();
        this.quantity = item.getQuantity();
        this.unit = item.getUnit();
        this.unitPrice = item.getUnitPrice();
        this.taxPercent = item.getTaxPercent();
        this.lineTotal = item.getLineTotal();
        this.receivedQuantity = item.getReceivedQuantity();
    }

    public static PoItemResponse from(PoItem item) {
        return new PoItemResponse(item);
    }
}