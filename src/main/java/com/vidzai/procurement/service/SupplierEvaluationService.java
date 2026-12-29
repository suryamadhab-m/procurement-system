package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.EvaluationRequest;
import com.vidzai.procurement.dto.EvaluationResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierPerformance;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierPerformanceRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class SupplierEvaluationService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierPerformanceRepository performanceRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final SupplierScorecardService scorecardService;   // asks Admin to review a low-rated supplier

    public SupplierEvaluationService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierPerformanceRepository performanceRepository,
            UserRepository userRepository,
            AuditLogService auditLogService,
            SupplierScorecardService scorecardService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.performanceRepository = performanceRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.scorecardService = scorecardService;
    }

    @Transactional
    public EvaluationResponse evaluate(
            Long poId, EvaluationRequest request, Long userId) {

        PurchaseOrder po = purchaseOrderRepository.findById(poId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Purchase order with ID " + poId + " not found"));

        if (po.getStatus() != PoStatus.DELIVERED
                && po.getStatus() != PoStatus.CLOSED) {
            throw new InvalidRequestStateException(
                    "Supplier can only be evaluated after delivery");
        }

        if (performanceRepository.existsByPurchaseOrder_Id(poId)) {
            throw new DuplicateResourceException(
                    "This purchase order has already been evaluated");
        }

        User evaluatedBy = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User with ID " + userId + " not found"));

        BigDecimal total = BigDecimal.valueOf(
                request.getOnTimeScore()
                        + request.getQualityScore()
                        + request.getPriceScore());

        BigDecimal overallScore = total.divide(
                BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);

        Supplier supplier = po.getSupplier();

        SupplierPerformance performance = new SupplierPerformance();
        performance.setPurchaseOrder(po);
        performance.setSupplier(supplier);
        performance.setOnTimeScore(request.getOnTimeScore());
        performance.setQualityScore(request.getQualityScore());
        performance.setPriceScore(request.getPriceScore());
        performance.setOverallScore(overallScore);
        performance.setRemarks(request.getRemarks());
        performance.setEvaluatedBy(evaluatedBy);

        SupplierPerformance saved =
                performanceRepository.save(performance);

        List<SupplierPerformance> performances =
                performanceRepository.findBySupplier_Id(supplier.getId());

        BigDecimal ratingTotal = performances.stream()
                .map(SupplierPerformance::getOverallScore)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal averageRating = ratingTotal.divide(
                BigDecimal.valueOf(performances.size()),
                2, RoundingMode.HALF_UP);

        supplier.setRating(averageRating);

        auditLogService.log(
                "SUPPLIER",
                supplier.getId(),
                "SUPPLIER_EVALUATED",
                userId,
                "PO " + po.getPoNumber()
                        + " evaluated. Overall score: " + overallScore);

        scorecardService.checkForReview(supplier, userId);

        return toResponse(saved);
    }

    private EvaluationResponse toResponse(
            SupplierPerformance performance) {

        EvaluationResponse response = new EvaluationResponse();
        response.setId(performance.getId());
        response.setPurchaseOrderId(
                performance.getPurchaseOrder().getId());
        response.setOnTimeScore(performance.getOnTimeScore());
        response.setQualityScore(performance.getQualityScore());
        response.setPriceScore(performance.getPriceScore());
        response.setOverallScore(performance.getOverallScore());
        response.setRemarks(performance.getRemarks());

        return response;
    }
}
