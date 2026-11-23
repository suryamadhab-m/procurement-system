package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class SupplierRequest {
    @NotBlank
    private String legalName;

    private String contactPerson;

    @NotBlank
    @Email
    private String email;

    @Pattern(regexp = "^[0-9]{10}$")
    private String phone;

    @Pattern(regexp = "^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][0-9A-Z]Z[0-9A-Z]$")
    private String gstNumber;

    @Pattern(regexp = "^[A-Z]{5}[0-9]{4}[A-Z]$")
    private String panNumber;

    private String addressLine;

    private String city;

    private String state;

    private String paymentTerms;

    @NotEmpty
    private List<Long> categoryIds;

}
