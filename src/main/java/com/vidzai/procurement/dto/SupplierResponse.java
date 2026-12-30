package com.vidzai.procurement.dto;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class SupplierResponse {
        private Long id;
        private String supplierCode;
        private String legalName;
        private String contactPerson;
        private String email;
        private String phone;
        private String gstNumber;
        private String panNumber;
        private String addressLine;
        private String city;
        private String state;
        private String country;
        private String paymentTerms;
        private SupplierStatus status;
        private BigDecimal rating;
        private Long registeredBy;
        private Long verifiedBy;
        private LocalDateTime verifiedAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<String> categoryNames;
        /** True when the supplier has a supplier portal login. */
        private boolean portalLogin;
        /** Only in the answer to a status change: what happened to the portal login (shown to Admin). */
        private String portalLoginMessage;

        public static SupplierResponse from(Supplier supplier) {

            SupplierResponse response = new SupplierResponse();

            response.setId(supplier.getId());
            response.setSupplierCode(supplier.getSupplierCode());
            response.setLegalName(supplier.getLegalName());
            response.setContactPerson(supplier.getContactPerson());
            response.setEmail(supplier.getEmail());
            response.setPhone(supplier.getPhone());
            response.setGstNumber(supplier.getGstNumber());
            response.setPanNumber(supplier.getPanNumber());
            response.setAddressLine(supplier.getAddressLine());
            response.setCity(supplier.getCity());
            response.setState(supplier.getState());
            response.setCountry(supplier.getCountry());
            response.setPaymentTerms(supplier.getPaymentTerms());
            response.setStatus(supplier.getStatus());
            response.setRating(supplier.getRating());
            response.setRegisteredBy(supplier.getRegisteredBy());
            response.setVerifiedBy(supplier.getVerifiedBy());
            response.setVerifiedAt(supplier.getVerifiedAt());
            response.setCreatedAt(supplier.getCreatedAt());
            response.setUpdatedAt(supplier.getUpdatedAt());

            response.setCategoryNames(
                    supplier.getCategories()
                            .stream()
                            .map(category -> category.getName())
                            .toList()
            );

            return response;
        }
}
