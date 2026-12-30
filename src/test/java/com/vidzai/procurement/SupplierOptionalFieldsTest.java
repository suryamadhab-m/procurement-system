package com.vidzai.procurement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidzai.procurement.dto.SupplierRequest;
import com.vidzai.procurement.dto.SupplierResponse;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.SupplierService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Registering a supplier: only legal name, email and a category are required.
 * Empty optional boxes (phone, GST, PAN) must not fail the format checks.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SupplierOptionalFieldsTest {

    @Autowired ObjectMapper objectMapper;
    @Autowired Validator validator;
    @Autowired SupplierService supplierService;
    @Autowired CategoryRepository categoryRepository;
    @Autowired UserRepository userRepository;

    @Test
    void emptyOptionalBoxesAreAcceptedAndStoredAsNotGiven() throws Exception {
        SupplierRequest request = fromForm("Odisha Tech Traders Pvt Ltd", "sales@odishatech.demo.local", "", "", "");

        assertThat(fieldsInError(request)).isEmpty();
        assertThat(request.getPhone()).isNull();
        assertThat(request.getGstNumber()).isNull();
        assertThat(request.getPanNumber()).isNull();
    }

    @Test
    void twoSuppliersWithoutGstCanBothBeRegistered() throws Exception {
        Long vikram = userRepository.findByEmployeeCode("PRO-001").orElseThrow().getId();

        SupplierResponse first = supplierService.create(
                fromForm("Odisha Tech Traders Pvt Ltd", "sales@odishatech.demo.local", "", "", ""), vikram);
        SupplierResponse second = supplierService.create(
                fromForm("Cuttack Stationers", "hello@cuttackstationers.demo.local", "", "", ""), vikram);

        assertThat(first.getStatus()).isEqualTo(SupplierStatus.PENDING_VERIFICATION);
        assertThat(second.getStatus()).isEqualTo(SupplierStatus.PENDING_VERIFICATION);
    }

    @Test
    void typedValuesAreTrimmedAndGstAndPanUpperCased() throws Exception {
        SupplierRequest request = fromForm("  Odisha Tech Traders Pvt Ltd ", " sales@odishatech.demo.local ",
                " 9000000206 ", "21aabco7788t1z3", "aabco7788t");

        assertThat(fieldsInError(request)).isEmpty();
        assertThat(request.getLegalName()).isEqualTo("Odisha Tech Traders Pvt Ltd");
        assertThat(request.getPhone()).isEqualTo("9000000206");
        assertThat(request.getGstNumber()).isEqualTo("21AABCO7788T1Z3");
        assertThat(request.getPanNumber()).isEqualTo("AABCO7788T");
    }

    @Test
    void wrongFormatsAreStillRefusedWithAClearMessage() throws Exception {
        SupplierRequest request = fromForm("Odisha Tech Traders Pvt Ltd", "sales@odishatech.demo.local",
                "+91 90000", "21AABCO", "AAB12");

        Set<ConstraintViolation<SupplierRequest>> violations = validator.validate(request);
        assertThat(violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet()))
                .containsExactlyInAnyOrder("phone", "gstNumber", "panNumber");
        assertThat(violations.stream().map(ConstraintViolation::getMessage))
                .contains("Phone must be exactly 10 digits");
    }

    @Test
    void legalNameAndEmailAreStillRequired() throws Exception {
        SupplierRequest request = fromForm("  ", "", "", "", "");

        assertThat(fieldsInError(request)).contains("legalName", "email");
    }

    /** Builds the request the way the browser sends it: JSON, with "" for every box left empty. */
    private SupplierRequest fromForm(String legalName, String email, String phone, String gst, String pan)
            throws Exception {
        Long category = categoryRepository.findByActiveTrue().get(0).getId();
        String json = objectMapper.writeValueAsString(new java.util.LinkedHashMap<String, Object>() {{
            put("legalName", legalName);
            put("contactPerson", "");
            put("email", email);
            put("phone", phone);
            put("gstNumber", gst);
            put("panNumber", pan);
            put("addressLine", "");
            put("city", "");
            put("state", "");
            put("paymentTerms", "");
            put("categoryIds", java.util.List.of(category));
        }});
        return objectMapper.readValue(json, SupplierRequest.class);
    }

    private Set<String> fieldsInError(SupplierRequest request) {
        return validator.validate(request).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }
}
