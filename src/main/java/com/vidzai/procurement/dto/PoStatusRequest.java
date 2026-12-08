//package com.vidzai.procurement.dto;
//
//public class PoStatusRequest {
//}

package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PoStatusRequest {

    @NotBlank(message = "Status is required")
    private String status;

    @Size(max = 500, message = "Remarks cannot exceed 500 characters")
    private String remarks;
}
