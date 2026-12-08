//package com.vidzai.procurement.dto;
//
//public class ReceiptLine {
//}

package com.vidzai.procurement.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class ReceiptLine {

    @NotNull(message = "PO item ID is required")
    private Long poItemId;

    @NotNull(message = "Received quantity is required")
    @DecimalMin(value = "0.01", message = "Received quantity must be greater than zero")
    private BigDecimal quantityReceived;
}

