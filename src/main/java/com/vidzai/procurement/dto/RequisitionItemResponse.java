package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.RequisitionItem;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
public class RequisitionItemResponse {

    private final Long id;
    private final String itemName;
    private final String specification;
    private final BigDecimal quantity;
    private final String unit;
    private final BigDecimal estimatedUnitPrice;
    private final BigDecimal lineTotal;
    private final Long preferredSupplierId;

    private RequisitionItemResponse(RequisitionItem item) {
        this.id = item.getId();
        this.itemName = item.getItemName();
        this.specification = item.getSpecification();
        this.quantity = item.getQuantity();
        this.unit = item.getUnit();
        this.estimatedUnitPrice = item.getEstimatedUnitPrice();
        this.lineTotal = item.getLineTotal();
        this.preferredSupplierId = item.getPreferredSupplier() == null
                ? null
                : item.getPreferredSupplier().getId();
    }

    public static RequisitionItemResponse from(RequisitionItem item) {
        return new RequisitionItemResponse(item);
    }
}
