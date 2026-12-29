package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.SupplierScorecardResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PoStatusHistory;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierPerformance;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.ComplaintRepository;
import com.vidzai.procurement.repository.PoStatusHistoryRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierPerformanceRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Supplier scorecard: rating, on-time %, late deliveries, complaints and recent evaluations.
 * Suppliers see their own; Procurement, Finance and Admin see any supplier's.
 * When an evaluation pulls an active supplier's rating below the review limit (Admin settings, default 2.5/5),
 * Admin is asked to review the supplier for suspension. The system flags it; Admin decides.
 */
@Service
public class SupplierScorecardService {

    private final SupplierRepository supplierRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final SupplierPerformanceRepository performanceRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PoStatusHistoryRepository historyRepository;
    private final ComplaintRepository complaintRepository;
    private final SettingsService settingsService;
    private final UserAccessService userAccessService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public SupplierScorecardService(SupplierRepository supplierRepository,
                                    SupplierUserRepository supplierUserRepository,
                                    SupplierPerformanceRepository performanceRepository,
                                    PurchaseOrderRepository purchaseOrderRepository,
                                    PoStatusHistoryRepository historyRepository,
                                    ComplaintRepository complaintRepository,
                                    SettingsService settingsService,
                                    UserAccessService userAccessService,
                                    NotificationService notificationService,
                                    AuditLogService auditLogService) {
        this.supplierRepository = supplierRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.performanceRepository = performanceRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.historyRepository = historyRepository;
        this.complaintRepository = complaintRepository;
        this.settingsService = settingsService;
        this.userAccessService = userAccessService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    /** Supplier portal: my own scorecard. */
    @Transactional(readOnly = true)
    public SupplierScorecardResponse mine(Long userId) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");
        Supplier supplier = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier account not found"))
                .getSupplier();
        return build(supplier);
    }

    /** Staff: any supplier's scorecard. */
    @Transactional(readOnly = true)
    public SupplierScorecardResponse forSupplier(Long userId, Long supplierId) {
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "FINANCE", "ADMIN");
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
        return build(supplier);
    }

    /**
     * Called after every evaluation. If an active supplier's rating is now below the review limit,
     * Admin is asked to review it. Returns true when a review was requested.
     */
    @Transactional
    public boolean checkForReview(Supplier supplier, Long evaluatedBy) {
        BigDecimal limit = settingsService.reviewRating();
        if (supplier.getStatus() != SupplierStatus.ACTIVE || supplier.getRating() == null
                || supplier.getRating().compareTo(limit) >= 0) {
            return false;
        }
        auditLogService.log("SUPPLIER", supplier.getId(), "REVIEW_REQUESTED", evaluatedBy,
                "Rating " + supplier.getRating() + "/5 is below the review limit " + limit + "/5");
        notificationService.notifyRole("ADMIN", "SUPPLIER_REVIEW_NEEDED", "Review supplier: " + supplier.getLegalName(),
                supplier.getLegalName() + "'s rating fell to " + supplier.getRating() + "/5 (limit " + limit
                        + "/5). Open its scorecard and decide whether to suspend it.", null);
        return true;
    }

    // ---------- helpers ----------

    private SupplierScorecardResponse build(Supplier supplier) {
        List<SupplierPerformance> evaluations = performanceRepository.findBySupplier_Id(supplier.getId());
        List<PurchaseOrder> orders = purchaseOrderRepository.findBySupplier_IdOrderByCreatedAtDesc(supplier.getId());

        int delivered = 0;
        int open = 0;
        int late = 0;
        long delaySum = 0;
        for (PurchaseOrder po : orders) {
            if (SupplierExitService.OPEN_ORDER_STATUSES.contains(po.getStatus())) {
                open++;
            }
            if (po.getStatus() == PoStatus.DELIVERED || po.getStatus() == PoStatus.CLOSED) {
                delivered++;
                Optional<LocalDate> deliveredOn = deliveredOn(po);
                if (deliveredOn.isPresent() && po.getExpectedDeliveryDate() != null
                        && deliveredOn.get().isAfter(po.getExpectedDeliveryDate())) {
                    late++;
                    delaySum += ChronoUnit.DAYS.between(po.getExpectedDeliveryDate(), deliveredOn.get());
                }
            }
        }

        BigDecimal limit = settingsService.reviewRating();
        boolean underReview = supplier.getStatus() == SupplierStatus.ACTIVE && supplier.getRating() != null
                && !evaluations.isEmpty() && supplier.getRating().compareTo(limit) < 0;

        List<SupplierScorecardResponse.Evaluation> recent = evaluations.stream()
                .sorted(Comparator.comparing(SupplierPerformance::getEvaluatedAt).reversed())
                .limit(5)
                .map(e -> new SupplierScorecardResponse.Evaluation(
                        e.getPurchaseOrder().getPoNumber(), e.getEvaluatedAt().toLocalDate(),
                        e.getOnTimeScore(), e.getQualityScore(), e.getPriceScore(), e.getOverallScore(), e.getRemarks()))
                .toList();

        return new SupplierScorecardResponse(
                supplier.getId(),
                supplier.getSupplierCode(),
                supplier.getLegalName(),
                supplier.getStatus().name(),
                evaluations.isEmpty() ? supplier.getRating() : average(evaluations.stream().map(SupplierPerformance::getOverallScore).toList()),
                evaluations.isEmpty() ? null : (int) Math.round(evaluations.stream()
                        .mapToInt(SupplierPerformance::getOnTimeScore).average().orElse(0) / 5.0 * 100),
                evaluations.isEmpty() ? null : average(evaluations.stream().map(e -> BigDecimal.valueOf(e.getQualityScore())).toList()),
                evaluations.isEmpty() ? null : average(evaluations.stream().map(e -> BigDecimal.valueOf(e.getPriceScore())).toList()),
                evaluations.size(),
                orders.size(),
                delivered,
                open,
                late,
                late == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(delaySum).divide(BigDecimal.valueOf(late), 1, RoundingMode.HALF_UP),
                complaintRepository.countBySupplier_Id(supplier.getId()),
                limit,
                underReview,
                recent);
    }

    /** The day the PO became DELIVERED (deliveredAt, or else its status history). */
    private Optional<LocalDate> deliveredOn(PurchaseOrder po) {
        if (po.getDeliveredAt() != null) {
            return Optional.of(po.getDeliveredAt().toLocalDate());
        }
        return historyRepository.findByPurchaseOrder_IdOrderByIdAsc(po.getId()).stream()
                .filter(h -> PoStatus.DELIVERED.name().equals(h.getToStatus()))
                .map(PoStatusHistory::getChangedAt)
                .filter(java.util.Objects::nonNull)
                .map(java.time.LocalDateTime::toLocalDate)
                .reduce((first, second) -> second);
    }

    private BigDecimal average(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return null;
        }
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
    }
}
