package com.vidzai.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class CreatePurchaseOrderRequest {

    @NotNull(message = "Requisition is required")
    private Long requisitionId;

    @NotNull(message = "Supplier is required")
    private Long supplierId;

    @NotNull(message = "Expected delivery date is required")
    @Future(message = "Expected delivery date must be in the future")
    private LocalDate expectedDeliveryDate;

    @Size(max = 50, message = "Payment terms must be at most 50 characters")
    private String paymentTerms;

    @Size(max = 255, message = "Delivery address must be at most 255 characters")
    private String deliveryAddress;

    @NotEmpty(message = "At least one item is required")
    @Valid
    private List<@Valid PoItemRequest> items = new ArrayList<>();
}