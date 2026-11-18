package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Body of PATCH /api/purchase-requests/{id}/status, e.g. {"status": "APPROVED"} */
@Getter
@Setter
@NoArgsConstructor
public class StatusUpdateDto {

    @NotBlank(message = "Status cannot be empty. Allowed values: APPROVED, REJECTED, CANCELLED")
    private String status;
}
