//package com.vidzai.procurement.dto;
//
//public class ReceiptRequest {
//}

package com.vidzai.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class ReceiptRequest {

    @NotEmpty(message = "At least one receipt line is required")
    @Valid
    private List<ReceiptLine> items;
}

