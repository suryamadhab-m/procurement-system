package com.vidzai.procurement.dto;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SupplierStatusRequest {

    @NotBlank
    private String status;

    private String remarks;
}
