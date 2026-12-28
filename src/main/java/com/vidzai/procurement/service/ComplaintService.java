package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.ComplaintCreate;
import com.vidzai.procurement.dto.ComplaintResponse;
import com.vidzai.procurement.entity.Complaint;
import com.vidzai.procurement.entity.ComplaintCategory;
import com.vidzai.procurement.entity.ComplaintStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.SupplierUser;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.ComplaintRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Complaint box (Milestone 5). Any signed-in staff member or supplier can raise a complaint.
 * The category decides the team that handles it: delivery, quality and supplier conduct → Procurement,
 * payment → Finance, portal issues and other → Admin. Admin can see and handle every complaint.
 * Flow: OPEN → IN_PROGRESS (handler starts) → RESOLVED (handler writes the resolution)
 *       → CLOSED (the person who raised it confirms) or back to OPEN (they reopen it).
 */
@Service
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final UserAccessService userAccessService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public ComplaintService(ComplaintRepository complaintRepository,
                            PurchaseOrderRepository purchaseOrderRepository,
                            SupplierUserRepository supplierUserRepository,
                            UserAccessService userAccessService,
                            NotificationService notificationService,
                            AuditLogService auditLogService) {
        this.complaintRepository = complaintRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.userAccessService = userAccessService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ComplaintResponse create(Long userId, ComplaintCreate body) {
        User user = userAccessService.requireUser(userId);
        ComplaintCategory category = parseCategory(body.category());
        boolean fromSupplier = user.hasRole("SUPPLIER");

        Complaint complaint = new Complaint();
        complaint.setComplaintNumber(nextNumber());
        complaint.setRaisedBy(user);
        complaint.setFromSupplier(fromSupplier);
        complaint.setCategory(category);
        complaint.setHandlerRole(category.handlerRole());
        complaint.setSubject(body.subject().trim());
        complaint.setDescription(body.description().trim());

        if (body.poNumber() != null && !body.poNumber().isBlank()) {
            PurchaseOrder po = purchaseOrderRepository.findByPoNumber(body.poNumber().trim().toUpperCase(Locale.ROOT))
                    .orElseThrow(() -> new ResourceNotFoundException("Purchase order " + body.poNumber() + " not found"));
            // A supplier can only point at its own orders
            if (fromSupplier && !po.getSupplier().getId().equals(ownSupplierId(userId))) {
                throw new ResourceNotFoundException("Purchase order " + body.poNumber() + " not found");
            }
            complaint.setPurchaseOrder(po);
            complaint.setSupplier(po.getSupplier());
        } else if (fromSupplier) {
            supplierUserRepository.findByUserId(userId).ifPresent(link -> complaint.setSupplier(link.getSupplier()));
        }

        Complaint saved = complaintRepository.save(complaint);
        auditLogService.log("COMPLAINT", saved.getId(), "CREATE", userId,
                saved.getComplaintNumber() + " (" + category + "): " + saved.getSubject());
        notificationService.notifyRole(saved.getHandlerRole(), "COMPLAINT_RAISED", "New complaint " + saved.getComplaintNumber(),
                user.getFullName() + " raised a " + label(category) + " complaint: " + saved.getSubject(), null);
        return ComplaintResponse.from(saved);
    }

    /** Admin sees all; others see what they raised plus what their team handles. */
    @Transactional(readOnly = true)
    public List<ComplaintResponse> list(Long userId) {
        User user = userAccessService.requireUser(userId);
        return complaintRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(complaint -> canSee(user, complaint))
                .map(ComplaintResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ComplaintResponse get(Long userId, Long id) {
        User user = userAccessService.requireUser(userId);
        Complaint complaint = find(id);
        if (!canSee(user, complaint)) {
            throw new ResourceNotFoundException("Complaint not found");
        }
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse start(Long userId, Long id) {
        User user = userAccessService.requireUser(userId);
        Complaint complaint = findForHandler(user, id);
        requireStatus(complaint, ComplaintStatus.OPEN);
        complaint.setStatus(ComplaintStatus.IN_PROGRESS);
        auditLogService.log("COMPLAINT", complaint.getId(), "IN_PROGRESS", userId, "Work started");
        notificationService.notifyUser(complaint.getRaisedBy().getId(), "COMPLAINT_IN_PROGRESS",
                complaint.getComplaintNumber() + " is being looked at",
                user.getFullName() + " started working on your complaint.", null);
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse resolve(Long userId, Long id, String resolution) {
        User user = userAccessService.requireUser(userId);
        Complaint complaint = findForHandler(user, id);
        if (complaint.getStatus() != ComplaintStatus.OPEN && complaint.getStatus() != ComplaintStatus.IN_PROGRESS) {
            throw new InvalidRequestStateException("Complaint is already " + complaint.getStatus());
        }
        complaint.setStatus(ComplaintStatus.RESOLVED);
        complaint.setResolution(resolution.trim());
        complaint.setResolvedBy(user);
        complaint.setResolvedAt(LocalDateTime.now());
        auditLogService.log("COMPLAINT", complaint.getId(), "RESOLVED", userId, resolution.trim());
        notificationService.notifyUser(complaint.getRaisedBy().getId(), "COMPLAINT_RESOLVED",
                complaint.getComplaintNumber() + " resolved",
                "Resolution: " + resolution.trim() + " Please close it, or reopen it if the problem remains.", null);
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse close(Long userId, Long id) {
        User user = userAccessService.requireUser(userId);
        Complaint complaint = findForRaiser(user, id);
        requireStatus(complaint, ComplaintStatus.RESOLVED);
        complaint.setStatus(ComplaintStatus.CLOSED);
        auditLogService.log("COMPLAINT", complaint.getId(), "CLOSED", userId, "Closed by the person who raised it");
        return ComplaintResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse reopen(Long userId, Long id) {
        User user = userAccessService.requireUser(userId);
        Complaint complaint = findForRaiser(user, id);
        requireStatus(complaint, ComplaintStatus.RESOLVED);
        complaint.setStatus(ComplaintStatus.OPEN);
        auditLogService.log("COMPLAINT", complaint.getId(), "REOPENED", userId, "Reopened: problem remains");
        notificationService.notifyRole(complaint.getHandlerRole(), "COMPLAINT_REOPENED",
                complaint.getComplaintNumber() + " reopened",
                user.getFullName() + " says the problem is not solved yet.", null);
        return ComplaintResponse.from(complaint);
    }

    /** Menu badge: complaints waiting for this user (to handle, or to confirm after resolution). */
    @Transactional(readOnly = true)
    public long waitingFor(Long userId) {
        User user = userAccessService.requireUser(userId);
        return complaintRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(c -> (isHandler(user, c)
                                && (c.getStatus() == ComplaintStatus.OPEN || c.getStatus() == ComplaintStatus.IN_PROGRESS))
                        || (isRaiser(user, c) && c.getStatus() == ComplaintStatus.RESOLVED))
                .count();
    }

    // ---------- helpers ----------

    private boolean isHandler(User user, Complaint complaint) {
        return user.hasRole("ADMIN") || user.hasRole(complaint.getHandlerRole());
    }

    private boolean isRaiser(User user, Complaint complaint) {
        return complaint.getRaisedBy().getId().equals(user.getId());
    }

    private boolean canSee(User user, Complaint complaint) {
        return isRaiser(user, complaint) || (!user.hasRole("SUPPLIER") && isHandler(user, complaint));
    }

    private Complaint findForHandler(User user, Long id) {
        Complaint complaint = find(id);
        if (!canSee(user, complaint)) {
            throw new ResourceNotFoundException("Complaint not found");
        }
        if (user.hasRole("SUPPLIER") || !isHandler(user, complaint)) {
            throw new ForbiddenActionException("Only the " + teamName(complaint.getHandlerRole())
                    + " team or Admin can work on this complaint");
        }
        return complaint;
    }

    private Complaint findForRaiser(User user, Long id) {
        Complaint complaint = find(id);
        if (!canSee(user, complaint)) {
            throw new ResourceNotFoundException("Complaint not found");
        }
        if (!isRaiser(user, complaint) && !user.hasRole("ADMIN")) {
            throw new ForbiddenActionException("Only the person who raised the complaint can do this");
        }
        return complaint;
    }

    private Complaint find(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));
    }

    private void requireStatus(Complaint complaint, ComplaintStatus expected) {
        if (complaint.getStatus() != expected) {
            throw new InvalidRequestStateException("Complaint is " + complaint.getStatus() + ", expected " + expected);
        }
    }

    private Long ownSupplierId(Long userId) {
        SupplierUser link = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier account not found"));
        return link.getSupplier().getId();
    }

    private ComplaintCategory parseCategory(String text) {
        try {
            return ComplaintCategory.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new BadRequestException("Unknown complaint category: " + text);
        }
    }

    /** CMP-2026-00001, CMP-2026-00002, ... */
    private String nextNumber() {
        String prefix = "CMP-" + LocalDate.now().getYear() + "-";
        long sequence = complaintRepository.countByComplaintNumberStartingWith(prefix) + 1;
        return prefix + String.format(Locale.ROOT, "%05d", sequence);
    }

    private String label(ComplaintCategory category) {
        return category.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private String teamName(String role) {
        return switch (role) {
            case "PROCUREMENT_OFFICER" -> "Procurement";
            case "FINANCE" -> "Finance";
            default -> "Admin";
        };
    }
}
