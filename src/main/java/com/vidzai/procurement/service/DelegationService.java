package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.DelegationCreate;
import com.vidzai.procurement.dto.DelegationOverview;
import com.vidzai.procurement.dto.DelegationResponse;
import com.vidzai.procurement.entity.ApprovalDelegation;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.ApprovalDelegationRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Approval delegation: an approver going on leave hands their approvals to a colleague who holds the same
 * approver role, or to an Admin (e.g. Manager Anita → Manager Karan) for a date range. The colleague then sees and can act on
 * those approvals; the action is recorded "on behalf of" the original approver.
 */
@Service
public class DelegationService {

    /** Roles that approve requisitions. */
    static final List<String> APPROVER_ROLES = List.of("MANAGER", "PROCUREMENT_OFFICER", "FINANCE");

    private final ApprovalDelegationRepository delegationRepository;
    private final UserRepository userRepository;
    private final UserAccessService userAccessService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public DelegationService(ApprovalDelegationRepository delegationRepository,
                             UserRepository userRepository,
                             UserAccessService userAccessService,
                             NotificationService notificationService,
                             AuditLogService auditLogService) {
        this.delegationRepository = delegationRepository;
        this.userRepository = userRepository;
        this.userAccessService = userAccessService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public DelegationOverview overview(Long userId) {
        User me = userAccessService.requireUser(userId);
        List<DelegationResponse> given = delegationRepository.findByFromUser_IdOrderByStartDateDesc(userId).stream()
                .map(DelegationResponse::from).toList();
        List<DelegationResponse> received = delegationRepository.findByToUser_IdOrderByStartDateDesc(userId).stream()
                .map(DelegationResponse::from).toList();
        return new DelegationOverview(given, received, candidates(me));
    }

    @Transactional
    public DelegationResponse create(Long userId, DelegationCreate body) {
        User from = userAccessService.requireUser(userId);
        if (approverRolesOf(from).isEmpty()) {
            throw new ForbiddenActionException("Only approvers (Manager, Procurement, Finance) can delegate approvals");
        }
        if (body.endDate().isBefore(body.startDate())) {
            throw new BadRequestException("End date cannot be before the start date");
        }
        if (body.endDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("The dates are already over");
        }
        if (body.toUserId().equals(userId)) {
            throw new BadRequestException("Choose a colleague, not yourself");
        }
        User to = userRepository.findById(body.toUserId())
                .filter(User::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Colleague not found"));
        if (candidates(from).stream().noneMatch(option -> option.id().equals(to.getId()))) {
            throw new BadRequestException(to.getFullName() + " does not have the same approver role as you");
        }
        boolean overlaps = delegationRepository.findByFromUser_IdAndActiveTrue(userId).stream()
                .anyMatch(d -> !d.getEndDate().isBefore(body.startDate()) && !d.getStartDate().isAfter(body.endDate()));
        if (overlaps) {
            throw new InvalidRequestStateException("You already have a delegation for some of these dates");
        }

        ApprovalDelegation delegation = new ApprovalDelegation();
        delegation.setFromUser(from);
        delegation.setToUser(to);
        delegation.setStartDate(body.startDate());
        delegation.setEndDate(body.endDate());
        delegation.setReason(body.reason() == null || body.reason().isBlank() ? null : body.reason().trim());
        ApprovalDelegation saved = delegationRepository.save(delegation);

        auditLogService.log("DELEGATION", saved.getId(), "CREATE", userId,
                from.getFullName() + " → " + to.getFullName() + " from " + body.startDate() + " to " + body.endDate());
        notificationService.notifyUser(to.getId(), "APPROVAL_DELEGATED", "You are covering approvals",
                from.getFullName() + " handed their approvals to you from " + body.startDate() + " to " + body.endDate()
                        + ". They appear in your Approvals list.", null);
        return DelegationResponse.from(saved);
    }

    @Transactional
    public DelegationResponse cancel(Long userId, Long id) {
        userAccessService.requireUser(userId);
        ApprovalDelegation delegation = delegationRepository.findById(id)
                .filter(d -> d.getFromUser().getId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Delegation not found"));
        delegation.setActive(false);
        auditLogService.log("DELEGATION", delegation.getId(), "CANCEL", userId, "Delegation cancelled");
        return DelegationResponse.from(delegation);
    }

    /** People who handed their approvals to this user and whose delegation is in effect today. */
    @Transactional(readOnly = true)
    public List<User> activeDelegatorsFor(Long userId) {
        return delegationRepository.findByToUser_IdAndActiveTrue(userId).stream()
                .filter(ApprovalDelegation::coversToday)
                .map(ApprovalDelegation::getFromUser)
                .filter(User::isActive)
                .toList();
    }

    // ---------- helpers ----------

    /** Active colleagues who share an approver role with this user, plus Admins (who can always cover). */
    private List<DelegationOverview.UserOption> candidates(User me) {
        Map<Long, DelegationOverview.UserOption> options = new LinkedHashMap<>();
        List<String> roles = new java.util.ArrayList<>(approverRolesOf(me));
        if (!roles.isEmpty()) {
            roles.add("ADMIN");
        }
        for (String role : roles) {
            for (User colleague : userRepository.findByRoles_NameAndActiveTrue(role)) {
                if (!colleague.getId().equals(me.getId())) {
                    options.putIfAbsent(colleague.getId(), new DelegationOverview.UserOption(colleague.getId(),
                            colleague.getFullName(), colleague.getDepartment() != null ? colleague.getDepartment().getName() : null));
                }
            }
        }
        return options.values().stream().sorted(Comparator.comparing(DelegationOverview.UserOption::fullName)).toList();
    }

    private List<String> approverRolesOf(User user) {
        return APPROVER_ROLES.stream().filter(user::hasRole).toList();
    }
}
