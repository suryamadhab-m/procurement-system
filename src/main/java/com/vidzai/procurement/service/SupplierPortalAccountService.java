package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.Role;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierUser;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.RoleRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Supplier portal logins for newly approved suppliers.
 *
 * When Admin makes a supplier ACTIVE, the supplier gets one portal login: a user with the SUPPLIER role,
 * using the supplier's registered email, linked to the supplier in supplier_users. Nobody chooses a password
 * for it: the account starts with a random one that no one knows, and the supplier sets its own with
 * "Forgot password" (an emailed code). An email tells the supplier how.
 *
 * A supplier that already has a login (Apex, Kalinga, Zenith in the demo data, or a second approval after a
 * suspension) is left as it is. If the email already belongs to a staff user or to another supplier's login,
 * no login is created; Admin sees this in the message and the audit log.
 */
@Service
public class SupplierPortalAccountService {

    private static final Logger log = LoggerFactory.getLogger(SupplierPortalAccountService.class);
    private static final String SUPPLIER_ROLE = "SUPPLIER";

    /** What happened to the supplier's portal login. */
    public enum Outcome { CREATED, LINKED, ALREADY_EXISTS, EMAIL_IN_USE }

    /** The outcome, the login's email, and a sentence for Admin. */
    public record Result(Outcome outcome, String email, String message) { }

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailRouter mailRouter;
    private final AuditLogService auditLogService;
    private final String frontendUrl;

    public SupplierPortalAccountService(UserRepository userRepository,
                                        RoleRepository roleRepository,
                                        SupplierUserRepository supplierUserRepository,
                                        PasswordEncoder passwordEncoder,
                                        MailRouter mailRouter,
                                        AuditLogService auditLogService,
                                        @Value("${app.frontend-url:http://localhost:3000}") String frontendUrl) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailRouter = mailRouter;
        this.auditLogService = auditLogService;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
    }

    /** True when the supplier already has a portal login. */
    @Transactional(readOnly = true)
    public boolean hasLogin(Long supplierId) {
        return !supplierUserRepository.findBySupplier_Id(supplierId).isEmpty();
    }

    /** Ids of all suppliers that have a portal login (for the Suppliers list). */
    @Transactional(readOnly = true)
    public Set<Long> supplierIdsWithLogin() {
        return new HashSet<>(supplierUserRepository.findSupplierIdsWithLogin());
    }

    /** Creates the supplier's portal login if it has none. Safe to call more than once. */
    @Transactional
    public Result ensureLogin(Supplier supplier, Long adminId) {
        String email = normalise(supplier.getEmail());

        if (hasLogin(supplier.getId())) {
            return new Result(Outcome.ALREADY_EXISTS, email,
                    "The supplier's portal login already exists.");
        }

        Optional<User> existing = userRepository.findByEmail(email);
        if (existing.isPresent()) {
            User user = existing.get();
            boolean supplierLogin = user.getRoles().stream().anyMatch(role -> SUPPLIER_ROLE.equals(role.getName()));
            boolean linkedElsewhere = supplierUserRepository.findByUserId(user.getId()).isPresent();
            if (supplierLogin && !linkedElsewhere) {
                link(user, supplier);
                auditLogService.log("SUPPLIER", supplier.getId(), "PORTAL_LOGIN_LINKED", adminId,
                        "Existing supplier login " + email + " linked to " + supplier.getSupplierCode());
                return new Result(Outcome.LINKED, email,
                        "Portal login " + email + " is linked to this supplier.");
            }
            auditLogService.log("SUPPLIER", supplier.getId(), "PORTAL_LOGIN_SKIPPED", adminId,
                    "Email " + email + " already belongs to another account; no portal login created");
            return new Result(Outcome.EMAIL_IN_USE, email,
                    "No portal login was created: " + email + " already belongs to another account. "
                            + "Give the supplier a different email to get a login.");
        }

        Role supplierRole = roleRepository.findByName(SUPPLIER_ROLE)
                .orElseThrow(() -> new ResourceNotFoundException("Role SUPPLIER does not exist"));

        User user = new User();
        user.setEmployeeCode(nextLoginCode());
        user.setFullName(displayName(supplier));
        user.setEmail(email);
        // A random password nobody knows: the supplier sets its own through "Forgot password".
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setPhone(supplier.getPhone());
        user.setActive(true);
        user.setRoles(new HashSet<>(Set.of(supplierRole)));
        User saved = userRepository.save(user);

        link(saved, supplier);
        auditLogService.log("SUPPLIER", supplier.getId(), "PORTAL_LOGIN_CREATED", adminId,
                "Portal login " + saved.getEmployeeCode() + " (" + email + ") created for "
                        + supplier.getSupplierCode());
        sendWelcomeEmail(supplier, email);

        return new Result(Outcome.CREATED, email,
                "Portal login created for " + email + ". The supplier sets its password with Forgot password.");
    }

    /**
     * Keeps the portal login in step when the supplier's email is edited: the login that used the old email
     * moves to the new one. Refused (409) when another account already uses the new email.
     */
    @Transactional
    public void syncLoginEmail(Supplier supplier, String oldEmail, Long userId) {
        String before = normalise(oldEmail);
        String after = normalise(supplier.getEmail());
        if (before == null || after == null || before.equals(after)) {
            return;
        }
        for (SupplierUser link : supplierUserRepository.findBySupplier_Id(supplier.getId())) {
            userRepository.findById(link.getUserId())
                    .filter(user -> before.equals(normalise(user.getEmail())))
                    .ifPresent(user -> {
                        if (userRepository.existsByEmail(after)) {
                            throw new DuplicateResourceException("Another account already uses " + after
                                    + ". The supplier's portal login would clash with it, so the email was not changed.");
                        }
                        user.setEmail(after);
                        userRepository.save(user);
                        auditLogService.log("SUPPLIER", supplier.getId(), "PORTAL_LOGIN_EMAIL_CHANGED", userId,
                                "Portal login email changed from " + before + " to " + after);
                    });
        }
    }

    private static String normalise(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private void link(User user, Supplier supplier) {
        SupplierUser link = new SupplierUser();
        link.setUserId(user.getId());
        link.setSupplier(supplier);
        supplierUserRepository.save(link);
    }

    /** SUPU-004, SUPU-005, ... continuing after the demo logins SUPU-001 to SUPU-003. */
    private String nextLoginCode() {
        int number = 1;
        String code;
        do {
            code = String.format("SUPU-%03d", number++);
        } while (userRepository.existsByEmployeeCode(code));
        return code;
    }

    private static String displayName(Supplier supplier) {
        String contact = supplier.getContactPerson();
        String name = contact == null || contact.isBlank()
                ? supplier.getLegalName()
                : contact.trim() + " (" + supplier.getLegalName() + ")";
        return name.length() > 120 ? name.substring(0, 120) : name;
    }

    private void sendWelcomeEmail(Supplier supplier, String email) {
        String greeting = supplier.getContactPerson() == null || supplier.getContactPerson().isBlank()
                ? "Hello," : "Hello " + supplier.getContactPerson().trim() + ",";

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setTo(email);
        mail.setSubject("Your supplier portal account is ready - Vidzai Digital");
        mail.setText(greeting + "\n\n"
                + supplier.getLegalName() + " has been approved as a supplier of Vidzai Digital.\n"
                + "Your supplier portal account uses this email address: " + email + "\n\n"
                + "To set your password:\n"
                + "1. Open " + frontendUrl + "/forgot-password\n"
                + "2. Enter " + email + " and ask for a code\n"
                + "3. Enter the code from the next email and choose your password\n\n"
                + "Then sign in at " + frontendUrl + " to see your purchase orders, keep your catalog up to date, "
                + "send quotations and submit invoices.\n\n"
                + "Vidzai Digital Procurement");
        try {
            mailRouter.send(mail);
            auditLogService.log("SUPPLIER", supplier.getId(), "PORTAL_LOGIN_EMAILED", null, email);
        } catch (RuntimeException ex) {
            // The login exists even if the email could not be sent; the supplier can still use Forgot password.
            log.warn("Could not send the portal login email to {}: {}", email, ex.getMessage());
            auditLogService.log("SUPPLIER", supplier.getId(), "EMAIL_FAILED", null, ex.getMessage());
        }
    }
}
