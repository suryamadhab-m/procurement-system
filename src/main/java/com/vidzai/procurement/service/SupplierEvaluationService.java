package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.EvaluationRequest;
import com.vidzai.procurement.dto.EvaluationResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierEvaluation;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierEvaluationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class SupplierEvaluationService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierEvaluationRepository evaluationRepository;
    private final AuditLogService auditLogService;

    public SupplierEvaluationService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierEvaluationRepository evaluationRepository,
            AuditLogService auditLogService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.evaluationRepository = evaluationRepository;
        this.auditLogService = auditLogService;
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

        if (evaluationRepository.existsByPurchaseOrder_Id(poId)) {
            throw new DuplicateResourceException(
                    "This purchase order has already been evaluated");
        }

        BigDecimal total = BigDecimal.valueOf(
                request.getOnTimeScore()
                        + request.getQualityScore()
                        + request.getPriceScore());

        BigDecimal overallScore = total.divide(
                BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);

        Supplier supplier = po.getSupplier();

        SupplierEvaluation evaluation = new SupplierEvaluation();
        evaluation.setPurchaseOrder(po);
        evaluation.setSupplier(supplier);
        evaluation.setOnTimeScore(request.getOnTimeScore());
        evaluation.setQualityScore(request.getQualityScore());
        evaluation.setPriceScore(request.getPriceScore());
        evaluation.setOverallScore(overallScore);
        evaluation.setRemarks(request.getRemarks());

        SupplierEvaluation saved =
                evaluationRepository.save(evaluation);

        List<SupplierEvaluation> evaluations =
                evaluationRepository.findBySupplier_Id(supplier.getId());

        BigDecimal ratingTotal = evaluations.stream()
                .map(SupplierEvaluation::getOverallScore)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal averageRating = ratingTotal.divide(
                BigDecimal.valueOf(evaluations.size()),
                2, RoundingMode.HALF_UP);

        supplier.setRating(averageRating);

        auditLogService.log(
                "SUPPLIER",
                supplier.getId(),
                "SUPPLIER_EVALUATED",
                userId,
                "PO " + po.getPoNumber()
                        + " evaluated. Overall score: " + overallScore);

        return toResponse(saved);
    }

    private EvaluationResponse toResponse(SupplierEvaluation evaluation) {

        EvaluationResponse response = new EvaluationResponse();

        response.setId(evaluation.getId());
        response.setPurchaseOrderId(
                evaluation.getPurchaseOrder().getId());
        response.setOnTimeScore(evaluation.getOnTimeScore());
        response.setQualityScore(evaluation.getQualityScore());
        response.setPriceScore(evaluation.getPriceScore());
        response.setOverallScore(evaluation.getOverallScore());
        response.setRemarks(evaluation.getRemarks());

        return response;
    }
}