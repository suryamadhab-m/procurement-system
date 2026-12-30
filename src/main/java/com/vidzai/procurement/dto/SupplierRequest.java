package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Locale;

/**
 * Register or edit a supplier. Only legal name, email and at least one category are required.
 *
 * Optional boxes left empty in the form arrive as "" (blank text). The setters below turn blank text into null,
 * so the format checks (@Pattern) run only when something was typed, and two suppliers without a GST number
 * do not clash on the unique gst_number column. Spaces are trimmed, and GST and PAN are upper-cased.
 */
@Getter
@Setter
@NoArgsConstructor
public class SupplierRequest {
    @NotBlank(message = "Legal name is required")
    private String legalName;

    private String contactPerson;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    private String email;

    @Pattern(regexp = "^[0-9]{10}$", message = "Phone must be exactly 10 digits")
    private String phone;

    @Pattern(regexp = "^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][0-9A-Z]Z[0-9A-Z]$",
            message = "GST number must be 15 characters, like 21AABCO7788T1Z3")
    private String gstNumber;

    @Pattern(regexp = "^[A-Z]{5}[0-9]{4}[A-Z]$", message = "PAN must be 10 characters, like AABCO7788T")
    private String panNumber;

    private String addressLine;

    private String city;

    private String state;

    private String paymentTerms;

    @NotEmpty(message = "Select at least one category")
    private List<Long> categoryIds;

    public void setLegalName(String legalName) {
        this.legalName = clean(legalName);
    }

    public void setContactPerson(String contactPerson) {
        this.contactPerson = clean(contactPerson);
    }

    public void setEmail(String email) {
        this.email = clean(email);
    }

    public void setPhone(String phone) {
        this.phone = clean(phone);
    }

    public void setGstNumber(String gstNumber) {
        String value = clean(gstNumber);
        this.gstNumber = value == null ? null : value.toUpperCase(Locale.ROOT);
    }

    public void setPanNumber(String panNumber) {
        String value = clean(panNumber);
        this.panNumber = value == null ? null : value.toUpperCase(Locale.ROOT);
    }

    public void setAddressLine(String addressLine) {
        this.addressLine = clean(addressLine);
    }

    public void setCity(String city) {
        this.city = clean(city);
    }

    public void setState(String state) {
        this.state = clean(state);
    }

    public void setPaymentTerms(String paymentTerms) {
        this.paymentTerms = clean(paymentTerms);
    }

    /** Trims the text; blank text becomes null (meaning "not given"). */
    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
