package com.vidzai.procurement.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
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
    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    /** Supplier portal logins are made when Admin approves a supplier, never on the Users screen. */
    private static final String SUPPLIER_ROLE = "SUPPLIER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final UserAccessService userAccessService;
    private final AuditLogService auditLogService;
    private final MailRouter mailRouter;
    private final String frontendUrl;

    public UserService(UserRepository userRepository,
        RoleRepository roleRepository,
        DepartmentRepository departmentRepository,
        UserAccessService userAccessService,
        AuditLogService auditLogService,
        MailRouter mailRouter,
        @Value("${app.frontend-url:http://localhost:3000}") String frontendUrl
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
        this.userAccessService = userAccessService;
        this.auditLogService = auditLogService;
        this.mailRouter = mailRouter;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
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
        // No password given: a random one nobody knows; the user sets their own with "Forgot password"
        boolean passwordGiven = request.getPassword() != null;
        user.setPasswordHash(PASSWORD_ENCODER.encode(
                passwordGiven ? request.getPassword() : UUID.randomUUID().toString()));
        user.setDepartment(department);
        if (request.getManagerId() != null) {
            user.setManager(findUser(request.getManagerId()));
        }
        user.setRoles(resolveStaffRoles(request.getRoles()));

        User saved = userRepository.save(user);
        auditLogService.log("USER", saved.getId(), "CREATE", adminId,
                "Created " + saved.getEmployeeCode() + " with roles " + rolesText(saved.getRoles()));
        sendWelcomeEmail(saved, passwordGiven);
        return UserResponse.from(saved);
    }

    /** ADMIN only (403). Replaces the user's roles with the given list. */
    @Transactional
    public UserResponse updateRoles(Long id, List<String> roleNames, Long adminId) {
        userAccessService.requireAnyRole(adminId, "ADMIN");

        User user = findUser(id);
        if (hasRole(user, SUPPLIER_ROLE)) {
            throw new BadRequestException("A supplier portal login keeps the Supplier role; it cannot be changed here");
        }
        Set<Role> newRoles = resolveStaffRoles(roleNames);
        if (user.getId().equals(adminId) && hasRole(user, "ADMIN")
                && newRoles.stream().noneMatch(role -> "ADMIN".equals(role.getName()))) {
            throw new BadRequestException("You cannot remove your own Admin role");
        }
        String before = rolesText(user.getRoles());
        user.setRoles(newRoles);

        User saved = userRepository.save(user);
        auditLogService.log("USER", saved.getId(), "UPDATE_ROLES", adminId,
                "Roles changed from " + before + " to " + rolesText(saved.getRoles()));
        return UserResponse.from(saved);
    }

    /** ADMIN only (403). Deactivated users cannot sign in; their history stays. An Admin cannot deactivate themselves. */
    @Transactional
    public UserResponse setActive(Long id, boolean active, Long adminId) {
        userAccessService.requireAnyRole(adminId, "ADMIN");

        User user = findUser(id);
        if (!active && user.getId().equals(adminId)) {
            throw new BadRequestException("You cannot deactivate your own account");
        }
        if (user.isActive() != active) {
            user.setActive(active);
            userRepository.save(user);
            auditLogService.log("USER", user.getId(), active ? "ACTIVATE" : "DEACTIVATE", adminId,
                    (active ? "Activated " : "Deactivated ") + user.getEmployeeCode());
        }
        return UserResponse.from(user);
    }

    // ---------------------------------------------------------------- helpers

    /** Roles for a staff account: the Supplier role is refused (supplier logins come from supplier approval). */
    private Set<Role> resolveStaffRoles(List<String> names) {
        Set<Role> roles = resolveRoles(names);
        if (roles.stream().anyMatch(role -> SUPPLIER_ROLE.equals(role.getName()))) {
            throw new BadRequestException(
                    "Supplier logins are created when Admin approves a supplier, not on the Users screen");
        }
        return roles;
    }

    private static boolean hasRole(User user, String roleName) {
        return user.getRoles().stream().anyMatch(role -> roleName.equals(role.getName()));
    }

    /** Tells the new user where to sign in, and (without a password given) how to set one. */
    private void sendWelcomeEmail(User user, boolean passwordGiven) {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setTo(user.getEmail());
        mail.setSubject("Your Vidzai Digital procurement account");
        mail.setText("Hello " + user.getFullName() + ",\n\n"
                + "An account has been created for you in the Vidzai Digital procurement system.\n"
                + "Sign-in email: " + user.getEmail() + "\n\n"
                + (passwordGiven
                    ? "Your administrator will give you your first password.\n"
                    : "To set your password, open " + frontendUrl + "/forgot-password, enter this email, "
                        + "and use the code we send you.\n")
                + "Then sign in at " + frontendUrl + ".\n\nVidzai Digital Procurement");
        try {
            mailRouter.send(mail);
        } catch (RuntimeException ex) {
            // The account exists even if the email fails; Forgot password still works.
            log.warn("Could not send the welcome email to {}: {}", user.getEmail(), ex.getMessage());
        }
    }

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