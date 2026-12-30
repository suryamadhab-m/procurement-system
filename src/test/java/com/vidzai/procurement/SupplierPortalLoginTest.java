package com.vidzai.procurement;

import com.vidzai.procurement.dto.SupplierRequest;
import com.vidzai.procurement.dto.SupplierResponse;
import com.vidzai.procurement.dto.SupplierStatusRequest;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.entity.SupplierUser;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.SupplierService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Admin approval gives a new supplier its supplier portal login, once. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SupplierPortalLoginTest {

    @Autowired SupplierService supplierService;
    @Autowired SupplierRepository supplierRepository;
    @Autowired SupplierUserRepository supplierUserRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @Test
    void approvingANewSupplierCreatesItsLinkedPortalLogin() {
        SupplierResponse registered = register("Odisha Tech Traders Pvt Ltd", "Sales@OdishaTech.demo.local");
        assertThat(registered.isPortalLogin()).isFalse();

        SupplierResponse approved = supplierService.changeStatus(registered.getId(), status("ACTIVE", null), id("ADM-001"));

        assertThat(approved.getStatus()).isEqualTo(SupplierStatus.ACTIVE);
        assertThat(approved.isPortalLogin()).isTrue();
        assertThat(approved.getPortalLoginMessage()).startsWith("Portal login created for sales@odishatech.demo.local");

        User login = userRepository.findByEmail("sales@odishatech.demo.local").orElseThrow();
        assertThat(login.getEmployeeCode()).startsWith("SUPU-");
        assertThat(login.isActive()).isTrue();
        assertThat(login.getRoles()).extracting("name").containsExactly("SUPPLIER");
        // Nobody knows the starting password: the supplier sets its own with Forgot password
        assertThat(passwordEncoder.matches("Demo@123", login.getPasswordHash())).isFalse();

        SupplierUser link = supplierUserRepository.findByUserId(login.getId()).orElseThrow();
        assertThat(link.getSupplier().getId()).isEqualTo(registered.getId());
    }

    @Test
    void approvingAgainAfterASuspensionDoesNotMakeASecondLogin() {
        SupplierResponse registered = register("Odisha Tech Traders Pvt Ltd", "sales@odishatech.demo.local");
        supplierService.changeStatus(registered.getId(), status("ACTIVE", null), id("ADM-001"));
        supplierService.changeStatus(registered.getId(), status("SUSPENDED", "Late deliveries"), id("PRO-001"));

        SupplierResponse reactivated = supplierService.changeStatus(registered.getId(), status("ACTIVE", null), id("ADM-001"));

        assertThat(reactivated.isPortalLogin()).isTrue();
        assertThat(reactivated.getPortalLoginMessage()).isNull();
        assertThat(supplierUserRepository.findBySupplier_Id(registered.getId())).hasSize(1);
    }

    @Test
    void aDemoSupplierKeepsItsExistingLogin() {
        Supplier apex = supplier("SUP-0001");
        long loginsBefore = supplierUserRepository.count();

        supplierService.changeStatus(apex.getId(), status("SUSPENDED", "Quality check"), id("PRO-001"));
        SupplierResponse reactivated = supplierService.changeStatus(apex.getId(), status("ACTIVE", null), id("ADM-001"));

        assertThat(reactivated.isPortalLogin()).isTrue();
        assertThat(reactivated.getPortalLoginMessage()).isNull();
        assertThat(supplierUserRepository.count()).isEqualTo(loginsBefore);
    }

    @Test
    void anEmailThatBelongsToStaffGetsNoSupplierLogin() {
        SupplierResponse registered = register("Rahul Hardware", "rahul.sharma@demo.local");

        SupplierResponse approved = supplierService.changeStatus(registered.getId(), status("ACTIVE", null), id("ADM-001"));

        assertThat(approved.getStatus()).isEqualTo(SupplierStatus.ACTIVE);
        assertThat(approved.isPortalLogin()).isFalse();
        assertThat(approved.getPortalLoginMessage()).contains("already belongs to another account");
        User rahul = userRepository.findByEmail("rahul.sharma@demo.local").orElseThrow();
        assertThat(rahul.getRoles()).extracting("name").doesNotContain("SUPPLIER");
    }

    @Test
    void theSupplierListShowsWhichSuppliersHaveALogin() {
        List<SupplierResponse> all = supplierService.getAll(null, null);

        assertThat(byCode(all, "SUP-0001").isPortalLogin()).isTrue();   // Apex: demo login
        assertThat(byCode(all, "SUP-0004").isPortalLogin()).isFalse();  // NovaTech: still pending, no login yet
    }

    @Test
    void changingASuppliersEmailMovesItsPortalLogin() {
        Supplier apex = supplier("SUP-0001");
        Long apexLogin = userRepository.findByEmail("sales@apexit.demo.local").orElseThrow().getId();

        supplierService.update(apex.getId(), edit(apex, "orders@apexit.demo.local"), id("PRO-001"));

        assertThat(userRepository.findById(apexLogin).orElseThrow().getEmail()).isEqualTo("orders@apexit.demo.local");
        assertThat(userRepository.findByEmail("sales@apexit.demo.local")).isEmpty();
    }

    @Test
    void anEmailUsedByAnotherAccountIsRefused() {
        Supplier apex = supplier("SUP-0001");

        assertThatThrownBy(() -> supplierService.update(apex.getId(), edit(apex, "rahul.sharma@demo.local"), id("PRO-001")))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Another account already uses rahul.sharma@demo.local");
    }

    private SupplierRequest edit(Supplier supplier, String newEmail) {
        SupplierRequest request = new SupplierRequest();
        request.setLegalName(supplier.getLegalName());
        request.setContactPerson(supplier.getContactPerson());
        request.setEmail(newEmail);
        request.setPhone(supplier.getPhone());
        request.setGstNumber(supplier.getGstNumber());
        request.setPanNumber(supplier.getPanNumber());
        request.setCategoryIds(supplier.getCategories().stream().map(category -> category.getId()).toList());
        return request;
    }

    private SupplierResponse register(String name, String email) {
        SupplierRequest request = new SupplierRequest();
        request.setLegalName(name);
        request.setContactPerson("Pradeep Nayak");
        request.setEmail(email);
        request.setCategoryIds(List.of(categoryRepository.findByActiveTrue().get(0).getId()));
        return supplierService.create(request, id("PRO-001"));
    }

    private SupplierStatusRequest status(String status, String remarks) {
        SupplierStatusRequest request = new SupplierStatusRequest();
        request.setStatus(status);
        request.setRemarks(remarks);
        return request;
    }

    private Supplier supplier(String code) {
        return supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals(code))
                .findFirst().orElseThrow();
    }

    private SupplierResponse byCode(List<SupplierResponse> suppliers, String code) {
        return suppliers.stream().filter(s -> s.getSupplierCode().equals(code)).findFirst().orElseThrow();
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
