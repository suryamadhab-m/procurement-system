package com.vidzai.procurement;

import com.vidzai.procurement.dto.CreateUserRequest;
import com.vidzai.procurement.dto.UserResponse;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The Admin Users screen: add users, change roles, activate or deactivate. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UserAdminScreenTest {

    @Autowired UserService userService;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @Test
    void aUserAddedWithoutAPasswordSetsTheirOwnLater() {
        CreateUserRequest request = newEmployee();
        request.setPassword("");                       // the form's empty box

        UserResponse created = userService.create(request, id("ADM-001"));

        User saved = userRepository.findById(created.getId()).orElseThrow();
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getEmail()).isEqualTo("priya.das@demo.local");
        assertThat(passwordEncoder.matches("Demo@123", saved.getPasswordHash())).isFalse();
    }

    @Test
    void aGivenPasswordWorks() {
        CreateUserRequest request = newEmployee();
        request.setPassword("Welcome@2027");

        UserResponse created = userService.create(request, id("ADM-001"));

        assertThat(passwordEncoder.matches("Welcome@2027",
                userRepository.findById(created.getId()).orElseThrow().getPasswordHash())).isTrue();
    }

    @Test
    void theSupplierRoleCannotBeGivenOnTheUsersScreen() {
        CreateUserRequest request = newEmployee();
        request.setRoles(List.of("SUPPLIER"));

        assertThatThrownBy(() -> userService.create(request, id("ADM-001")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Supplier logins are created when Admin approves a supplier");
        assertThatThrownBy(() -> userService.updateRoles(id("EMP-001"), List.of("SUPPLIER"), id("ADM-001")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void aSupplierLoginKeepsItsRole() {
        assertThatThrownBy(() -> userService.updateRoles(id("SUPU-001"), List.of("EMPLOYEE"), id("ADM-001")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("keeps the Supplier role");
    }

    @Test
    void anAdminCannotRemoveTheirOwnAdminRoleOrDeactivateThemselves() {
        Long admin = id("ADM-001");

        assertThatThrownBy(() -> userService.updateRoles(admin, List.of("FINANCE"), admin))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("own Admin role");
        assertThatThrownBy(() -> userService.setActive(admin, false, admin))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("own account");
    }

    @Test
    void rolesChangeAndUsersCanBeDeactivatedAndActivatedAgain() {
        Long rahul = id("EMP-001");

        assertThat(userService.updateRoles(rahul, List.of("EMPLOYEE", "MANAGER"), id("ADM-001")).getRoles())
                .containsExactly("EMPLOYEE", "MANAGER");

        assertThat(userService.setActive(rahul, false, id("ADM-001")).isActive()).isFalse();
        assertThat(userRepository.findById(rahul).orElseThrow().isActive()).isFalse();
        assertThat(userService.setActive(rahul, true, id("ADM-001")).isActive()).isTrue();
    }

    private CreateUserRequest newEmployee() {
        CreateUserRequest r = new CreateUserRequest();
        r.setEmployeeCode("EMP-010");
        r.setFullName("Priya Das");
        r.setEmail("Priya.Das@demo.local");
        r.setDepartmentId(userRepository.findByEmployeeCode("EMP-001").orElseThrow().getDepartment().getId());
        r.setManagerId(id("MGR-001"));
        r.setRoles(List.of("EMPLOYEE"));
        return r;
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
