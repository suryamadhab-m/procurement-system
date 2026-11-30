package com.vidzai.procurement;

import com.vidzai.procurement.dto.CreateUserRequest;
import com.vidzai.procurement.dto.UserResponse;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Proves the user rules: ADMIN only, no duplicates, passwords are hashed. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UserServiceTest {

    @Autowired UserService userService;
    @Autowired UserRepository userRepository;

    private User user(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow();
    }

    private CreateUserRequest validRequest() {
        CreateUserRequest r = new CreateUserRequest();
        r.setEmployeeCode("EMP-900");
        r.setFullName("Test User");
        r.setEmail("test.user@demo.local");
        r.setPassword("Passw0rd123");
        r.setDepartmentId(user("EMP-001").getDepartment().getId());
        r.setManagerId(user("MGR-001").getId());
        r.setRoles(List.of("EMPLOYEE"));
        return r;
    }

    @Test
    void employeeCannotCreateUser() {
        Long rahul = user("EMP-001").getId();

        assertThrows(ForbiddenActionException.class, () -> userService.create(validRequest(), rahul));
    }

    @Test
    void duplicateEmailIsRejected() {
        Long admin = user("ADM-001").getId();
        CreateUserRequest request = validRequest();
        request.setEmail("rahul.sharma@demo.local");   // already used by Rahul

        assertThrows(DuplicateResourceException.class, () -> userService.create(request, admin));
    }

    @Test
    void passwordIsStoredAsHash() {
        Long admin = user("ADM-001").getId();

        UserResponse created = userService.create(validRequest(), admin);

        assertThat(created.getEmployeeCode()).isEqualTo("EMP-900");
        assertThat(created.getRoles()).containsExactly("EMPLOYEE");
        String stored = userRepository.findById(created.getId()).orElseThrow().getPasswordHash();
        assertThat(stored).isNotEqualTo("Passw0rd123").startsWith("$2");
    }
}