package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
public class RequisitionItemRequest {

    @NotBlank(message = "Item name is required")
    @Size(max = 150, message = "Item name must be at most 150 characters")
    private String itemName;

    @Size(max = 500, message = "Specification must be at most 500 characters")
    private String specification;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    @Digits(integer = 10, fraction = 2, message = "Quantity can have at most 2 decimal places")
    private BigDecimal quantity;

    @Size(max = 20, message = "Unit must be at most 20 characters")
    private String unit = "NOS";

    @NotNull(message = "Estimated unit price is required")
    @Positive(message = "Estimated unit price must be greater than zero")
    @Digits(integer = 13, fraction = 2, message = "Estimated unit price can have at most 2 decimal places")
    private BigDecimal estimatedUnitPrice;

    private Long preferredSupplierId;
}
