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

/**
 * Data sent by the client to create or update a purchase request.
 * The validation annotations produce the error messages returned to the user.
 * requestId, status, createdAt and updatedAt are NOT accepted from the client.
 */
@Getter
@Setter
@NoArgsConstructor
public class PurchaseRequestDto {

    @NotBlank(message = "Requester name cannot be empty")
    @Size(max = 100, message = "Requester name must be at most 100 characters")
    private String requesterName;

    @NotBlank(message = "Department cannot be empty")
    @Size(max = 50, message = "Department must be at most 50 characters")
    private String department;

    @NotBlank(message = "Item name cannot be empty")
    @Size(max = 150, message = "Item name must be at most 150 characters")
    private String itemName;

    @NotBlank(message = "Category cannot be empty")
    @Size(max = 100, message = "Category must be at most 100 characters")
    private String category;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    private Integer quantity;

    @NotNull(message = "Estimated price is required")
    @Positive(message = "Estimated price must be greater than zero")
    @Digits(integer = 13, fraction = 2, message = "Estimated price can have at most 2 decimal places")
    private BigDecimal estimatedPrice;

    @NotBlank(message = "Justification cannot be empty")
    @Size(max = 500, message = "Justification must be at most 500 characters")
    private String justification;
}
