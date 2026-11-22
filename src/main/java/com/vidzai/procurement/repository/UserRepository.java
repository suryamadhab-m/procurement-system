package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmployeeCode(String employeeCode);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByEmployeeCode(String employeeCode);

    /** All active users with a role, e.g. every FINANCE user (for notifications). */
    List<User> findByRoles_NameAndActiveTrue(String roleName);
}