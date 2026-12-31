
package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.SelectionWeights;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierPerformanceRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class SupplierSelectionService {

    public record SupplierScore(
            Supplier supplier,
            BigDecimal total,
            int leadDays,
            double price,
            double rating,
            double onTime,
            double delivery,
            double score
    ) {}

    public record SelectionResult(
            SupplierScore winner,
            List<SupplierScore> compared,
            Map<Long, BigDecimal> unitPrices
    ) {
        public String note() {
            return String.format(
                    Locale.ROOT,
                    "Score %.2f/100 (price %.0f, rating %.0f, on-time %.0f, delivery %.0f); "
                            + "%d supplier(s) compared",
                    winner.score(),
                    winner.price(),
                    winner.rating(),
                    winner.onTime(),
                    winner.delivery(),
                    compared.size()
            );
        }
    }

    private record CandidateData(
            Supplier supplier,
            BigDecimal total,
            int leadDays,
            Map<Long, BigDecimal> unitPrices
    ) {}

    private final SupplierRepository supplierRepository;
    private final SupplierProductRepository supplierProductRepository;
    private final SupplierPerformanceRepository supplierPerformanceRepository;
    private final SettingsService settingsService;   // Admin-editable weights (null in plain unit tests)

    public SupplierSelectionService(
            SupplierRepository supplierRepository,
            SupplierProductRepository supplierProductRepository,
            SupplierPerformanceRepository supplierPerformanceRepository,
            SettingsService settingsService
    ) {
        this.supplierRepository = supplierRepository;
        this.supplierProductRepository = supplierProductRepository;
        this.supplierPerformanceRepository = supplierPerformanceRepository;
        this.settingsService = settingsService;
    }

    /** Weights from Admin settings, or the defaults 40 / 30 / 20 / 10. */
    private SelectionWeights weights() {
        return settingsService == null ? SelectionWeights.DEFAULT : settingsService.weights();
    }

    @Transactional(readOnly = true)
    public Optional<SelectionResult> select(PurchaseRequisition requisition) {
        return select(requisition, List.of());
    }

    /** Same as select(requisition), but never picks the suppliers in excludedSupplierIds. */
    @Transactional(readOnly = true)
    public Optional<SelectionResult> select(PurchaseRequisition requisition, Collection<Long> excludedSupplierIds) {

        List<Supplier> candidates = supplierRepository.findByFilters(
                SupplierStatus.ACTIVE,
                requisition.getCategory().getId()
        );

        List<CandidateData> eligible = candidates.stream()
                .filter(supplier -> !excludedSupplierIds.contains(supplier.getId()))
                .filter(supplier -> hasAllItems(supplier, requisition))
                .map(supplier -> buildCandidateData(supplier, requisition))
                .toList();

        if (eligible.isEmpty()) {
            return Optional.empty();
        }

        BigDecimal cheapestTotal = eligible.stream()
                .map(CandidateData::total)
                .min(BigDecimal::compareTo)
                .orElseThrow();

        int fastestLeadDays = eligible.stream()
                .mapToInt(CandidateData::leadDays)
                .min()
                .orElseThrow();

        List<SupplierScore> compared = eligible.stream()
                .map(candidate -> calculateScore(
                        candidate,
                        cheapestTotal,
                        fastestLeadDays
                ))
                .toList();


        SupplierScore winner = compared.stream()
                .sorted(
                        Comparator.comparingDouble(SupplierScore::score)
                                .reversed()
                                .thenComparing(SupplierScore::total)
                                .thenComparing(
                                        score -> isPreferred(
                                                score.supplier(),
                                                requisition
                                        ) ? 0 : 1
                                )
                                .thenComparing(score -> score.supplier().getId())
                )
                .findFirst()
                .orElseThrow();

        CandidateData winningCandidate = eligible.stream()
                .filter(candidate ->
                        candidate.supplier().getId()
                                .equals(winner.supplier().getId())
                )
                .findFirst()
                .orElseThrow();

        return Optional.of(
                new SelectionResult(
                        winner,
                        compared,
                        winningCandidate.unitPrices()
                )
        );
    }

    private boolean hasAllItems(
            Supplier supplier,
            PurchaseRequisition requisition
    ) {
        return requisition.getItems().stream().allMatch(item -> {

            var product = supplierProductRepository
                    .findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(
                            supplier.getId(),
                            item.getItemName()
                    );

            return product.isPresent()
                    && product.get().getAvailableQty()
                    .compareTo(item.getQuantity()) >= 0;
        });
    }

    private CandidateData buildCandidateData(
            Supplier supplier,
            PurchaseRequisition requisition
    ) {
        BigDecimal total = BigDecimal.ZERO;
        int leadDays = 0;

        Map<Long, BigDecimal> unitPrices = new HashMap<>();

        for (var item : requisition.getItems()) {

            var product = supplierProductRepository
                    .findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(
                            supplier.getId(),
                            item.getItemName()
                    )
                    .orElseThrow();

            BigDecimal unitPrice = product.getUnitPrice();

            BigDecimal lineTotal =
                    unitPrice.multiply(item.getQuantity());

            total = total.add(lineTotal);

            leadDays = Math.max(
                    leadDays,
                    product.getLeadTimeDays()
            );

            unitPrices.put(item.getId(), unitPrice);
        }

        return new CandidateData(
                supplier,
                total,
                leadDays,
                unitPrices
        );
    }

    private double calculateRating(Supplier supplier) {

        double rating = supplier.getRating() == null
                ? 3.0
                : supplier.getRating().doubleValue();

        return (rating / 5.0) * 100.0;
    }

    private double calculateOnTime(Supplier supplier) {

        var performances = supplierPerformanceRepository
                .findBySupplier_Id(supplier.getId());

        if (performances.isEmpty()) {
            return 60.0;
        }

        double average = performances.stream()
                .mapToInt(performance -> performance.getOnTimeScore())
                .average()
                .orElse(3.0);

        return (average / 5.0) * 100.0;
    }

    private SupplierScore calculateScore(
            CandidateData candidate,
            BigDecimal cheapestTotal,
            int fastestLeadDays
    ) {

        double price = cheapestTotal
                .divide(candidate.total(), 4, RoundingMode.HALF_UP)
                .doubleValue() * 100.0;

        double rating = calculateRating(candidate.supplier());

        double onTime = calculateOnTime(candidate.supplier());

        double delivery = ((double) fastestLeadDays
                / candidate.leadDays()) * 100.0;

        SelectionWeights w = weights();
        double score = (price * w.price()
                + rating * w.rating()
                + onTime * w.onTime()
                + delivery * w.delivery()) / 100.0;

        return new SupplierScore(
                candidate.supplier(),
                candidate.total(),
                candidate.leadDays(),
                price,
                rating,
                onTime,
                delivery,
                score
        );
    }

    private boolean isPreferred(
            Supplier supplier,
            PurchaseRequisition requisition
    ) {
        return requisition.getItems().stream()
                .anyMatch(item ->
                        item.getPreferredSupplier() != null
                                && item.getPreferredSupplier().getId()
                                .equals(supplier.getId())
                );
    }
}
