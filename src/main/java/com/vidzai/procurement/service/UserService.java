package com.vidzai.procurement.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vidzai.procurement.dto.CreateUserRequest;
import com.vidzai.procurement.dto.UserResponse;
import com.vidzai.procurement.entity.Department;
import com.vidzai.procurement.entity.Role;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.DepartmentRepository;
import com.vidzai.procurement.repository.RoleRepository;
import com.vidzai.procurement.repository.UserRepository;

/*User management: list, view, create, (Admin only) and change roles (ADMIN) only. */
@Service 
public class UserService {
    // created directly
    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final UserAccessService userAccessService;
    private final AuditLogService auditLogService;

    public UserService(UserRepository userRepository,
        RoleRepository roleRepository,
        DepartmentRepository departmentRepository,
        UserAccessService userAccessService,
        AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
        this.userAccessService = userAccessService;
        this.auditLogService = auditLogService;
    }

    @Transactional (readOnly = true)
    public List<UserResponse> getAll() {
        return  userRepository.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional (readOnly = true)
    public UserResponse getById(Long id) {
        return UserResponse.from(findUser(id));
    }

    /** ADMIN only (403). Duplicate email or employee code gives 409. The password is stored as a BCrypt hash. */
    @Transactional
    public UserResponse create(CreateUserRequest request, Long adminId) {
        userAccessService.requireAnyRole(adminId, "ADMIN");

        String code = request.getEmployeeCode().trim();
        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmployeeCode(code)) {
            throw new DuplicateResourceException("A user with employee code " + code + " already exists");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("A user with email " + email + " already exists");
        }

        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Department with ID " + request.getDepartmentId() + " does not exist"));

        User user = new User();
        user.setEmployeeCode(code);
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPasswordHash(PASSWORD_ENCODER.encode(request.getPassword()));
        user.setDepartment(department);
        if (request.getManagerId() != null) {
            user.setManager(findUser(request.getManagerId()));
        }
        user.setRoles(resolveRoles(request.getRoles()));

        User saved = userRepository.save(user);
        auditLogService.log("USER", saved.getId(), "CREATE", adminId,
                "Created " + saved.getEmployeeCode() + " with roles " + rolesText(saved.getRoles()));
        return UserResponse.from(saved);
    }

    /** ADMIN only (403). Replaces the user's roles with the given list. */
    @Transactional
    public UserResponse updateRoles(Long id, List<String> roleNames, Long adminId) {
        userAccessService.requireAnyRole(adminId, "ADMIN");

        User user = findUser(id);
        String before = rolesText(user.getRoles());
        user.setRoles(resolveRoles(roleNames));

        User saved = userRepository.save(user);
        auditLogService.log("USER", saved.getId(), "UPDATE_ROLES", adminId,
                "Roles changed from " + before + " to " + rolesText(saved.getRoles()));
        return UserResponse.from(saved);
    }

    // ---------------------------------------------------------------- helpers

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User with ID " + id + " does not exist"));
    }

    /** Role names to Role rows. Unknown name gives 400, empty list gives 400. */
    private Set<Role> resolveRoles(List<String> names) {
        if (names == null || names.isEmpty()) {
            throw new BadRequestException("At least one role is required");
        }
        Set<Role> roles = new HashSet<>();
        for (String name : names) {
            String clean = name == null ? "" : name.trim().toUpperCase();
            roles.add(roleRepository.findByName(clean)
                    .orElseThrow(() -> new BadRequestException("Unknown role: " + name)));
        }
        return roles;
    }

    private String rolesText(Set<Role> roles) {
        return roles.stream().map(Role::getName).sorted().toList().toString();
    }
}