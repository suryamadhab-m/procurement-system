package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.BudgetUtilizationReportResponse;
import com.vidzai.procurement.dto.BudgetUtilizationReportRow;
import com.vidzai.procurement.dto.SpendReportResponse;
import com.vidzai.procurement.dto.SpendReportRow;
import com.vidzai.procurement.dto.SupplierPerformanceReportResponse;
import com.vidzai.procurement.dto.SupplierPerformanceReportRow;
import com.vidzai.procurement.entity.Budget;
import com.vidzai.procurement.entity.SupplierPerformance;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.repository.BudgetRepository;
import com.vidzai.procurement.repository.SupplierPerformanceRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ReportService {

    private static final String[] REPORT_VIEWERS = {"MANAGER", "PROCUREMENT_OFFICER", "FINANCE", "ADMIN"};
    private static final String[] SUPPLIER_REPORT_VIEWERS = {"PROCUREMENT_OFFICER", "FINANCE", "ADMIN"};

    private final JdbcTemplate jdbcTemplate;
    private final SupplierPerformanceRepository supplierPerformanceRepository;
    private final BudgetRepository budgetRepository;
    private final BudgetService budgetService;
    private final UserAccessService userAccessService;
    private final ReportExportService reportExportService;

    public ReportService(JdbcTemplate jdbcTemplate,
                         SupplierPerformanceRepository supplierPerformanceRepository,
                         BudgetRepository budgetRepository,
                         BudgetService budgetService,
                         UserAccessService userAccessService,
                         ReportExportService reportExportService) {
        this.jdbcTemplate = jdbcTemplate;
        this.supplierPerformanceRepository = supplierPerformanceRepository;
        this.budgetRepository = budgetRepository;
        this.budgetService = budgetService;
        this.userAccessService = userAccessService;
        this.reportExportService = reportExportService;
    }

    @Transactional(readOnly = true)
    public SpendReportResponse spend(String groupByText, LocalDate from, LocalDate to, Long userId) {
        User user = requireReportViewer(userId);
        String groupBy = parseGroupBy(groupByText);
        LocalDate fiscalYearStart = fiscalYearStart();
        LocalDate resolvedFrom = from == null ? fiscalYearStart : from;
        LocalDate resolvedTo = to == null ? fiscalYearStart.plusYears(1).minusDays(1) : to;
        validateDateRange(resolvedFrom, resolvedTo);
        Long departmentScope = departmentScope(user);

        Map<Long, BigDecimal> allocatedByDepartment = new LinkedHashMap<>();
        budgetRepository.findAllByFiscalYearOrderByDepartment_Code(budgetService.currentFiscalYear())
                .forEach(budget -> allocatedByDepartment.put(
                        budget.getDepartment().getId(), budget.getAllocatedAmount()));

        String scopeClause = departmentScope == null ? "" : " AND pr.department_id = ?";
        String sql = spendSql(groupBy, scopeClause);
        List<Object> parameters = new ArrayList<>(List.of(resolvedFrom, resolvedTo));
        if (departmentScope != null) {
            parameters.add(departmentScope);
        }
        List<SpendReportRow> rows = jdbcTemplate.query(sql, (resultSet, rowNumber) -> {
            String key = resultSet.getString("report_key");
            BigDecimal total = money(resultSet.getBigDecimal("total_spend"));
            BigDecimal allocated = groupBy.equals("department")
                    ? allocatedByDepartment.getOrDefault(resultSet.getLong("department_id"), BigDecimal.ZERO)
                    : null;
            return new SpendReportRow(
                    key,
                    resultSet.getLong("po_count"),
                    total,
                    allocated,
                    allocated == null ? null : percentage(total, allocated));
        }, parameters.toArray());
        if (!groupBy.equals("month")) {
            rows = rows.stream()
                    .sorted(Comparator.comparing(SpendReportRow::totalSpend).reversed())
                    .toList();
        }
        BigDecimal totalSpend = rows.stream()
                .map(SpendReportRow::totalSpend)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new SpendReportResponse(groupBy, resolvedFrom, resolvedTo, "INR", money(totalSpend), rows);
    }

    @Transactional(readOnly = true)
    public SupplierPerformanceReportResponse supplierPerformance(Long userId) {
        userAccessService.requireAnyRole(userId, SUPPLIER_REPORT_VIEWERS);
        Map<String, SupplierTotals> totalsBySupplier = new LinkedHashMap<>();

        for (SupplierPerformance evaluation : supplierPerformanceRepository.findAllForReport()) {
            String supplierCode = evaluation.getSupplier().getSupplierCode();
            SupplierTotals totals = totalsBySupplier.computeIfAbsent(
                    supplierCode, ignored -> new SupplierTotals(
                            supplierCode, evaluation.getSupplier().getLegalName()));
            totals.evaluationCount++;
            totals.onTimeTotal += evaluation.getOnTimeScore();
            totals.qualityTotal += evaluation.getQualityScore();
            totals.priceTotal += evaluation.getPriceScore();
            totals.overallTotal = totals.overallTotal.add(evaluation.getOverallScore());
            if (totals.latestEvaluationAt == null
                    || evaluation.getEvaluatedAt().isAfter(totals.latestEvaluationAt)) {
                totals.latestEvaluationAt = evaluation.getEvaluatedAt();
            }
        }

        List<SupplierPerformanceReportRow> rows = totalsBySupplier.values().stream()
                .map(totals -> new SupplierPerformanceReportRow(
                        totals.supplierCode,
                        totals.supplierName,
                        totals.evaluationCount,
                        average(totals.onTimeTotal, totals.evaluationCount),
                        average(totals.qualityTotal, totals.evaluationCount),
                        average(totals.priceTotal, totals.evaluationCount),
                        totals.overallTotal.divide(
                                BigDecimal.valueOf(totals.evaluationCount), 2, RoundingMode.HALF_UP),
                        totals.latestEvaluationAt))
                .sorted(Comparator.comparing(SupplierPerformanceReportRow::supplierName,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new SupplierPerformanceReportResponse(rows);
    }

    @Transactional(readOnly = true)
    public BudgetUtilizationReportResponse budgetUtilization(Long userId) {
        User user = requireReportViewer(userId);
        Long departmentScope = departmentScope(user);
        String fiscalYear = budgetService.currentFiscalYear();

        List<BudgetUtilizationReportRow> rows = budgetRepository
                .findAllByFiscalYearOrderByDepartment_Code(fiscalYear)
                .stream()
                .filter(budget -> departmentScope == null
                        || departmentScope.equals(budget.getDepartment().getId()))
                .map(this::toBudgetRow)
                .toList();
        return new BudgetUtilizationReportResponse(fiscalYear, rows);
    }

    @Transactional(readOnly = true)
    public byte[] export(String typeText, String formatText, String groupBy,
                         LocalDate from, LocalDate to, Long userId) throws IOException {
        String type = normalize(typeText);
        String format = normalize(formatText);
        if (!format.equals("pdf") && !format.equals("xlsx")) {
            throw new BadRequestException("Report format must be pdf or xlsx");
        }

        ReportTable table = switch (type) {
            case "spend" -> spendTable(spend(groupBy, from, to, userId));
            case "supplier-performance" -> supplierPerformanceTable(supplierPerformance(userId));
            case "budget-utilization" -> budgetTable(budgetUtilization(userId));
            default -> throw new BadRequestException(
                    "Unknown report type: " + typeText
                            + ". Supported reports: spend, supplier-performance, budget-utilization");
        };
        return reportExportService.export(table.title(), table.headers(), table.rows(), format);
    }

    private User requireReportViewer(Long userId) {
        return userAccessService.requireAnyRole(userId, REPORT_VIEWERS);
    }

    private Long departmentScope(User user) {
        boolean managerOnly = user.hasRole("MANAGER")
                && !user.hasRole("PROCUREMENT_OFFICER")
                && !user.hasRole("FINANCE")
                && !user.hasRole("ADMIN");
        if (!managerOnly) {
            return null;
        }
        if (user.getDepartment() == null) {
            throw new ForbiddenActionException("Manager must be assigned to a department to view reports");
        }
        return user.getDepartment().getId();
    }

    private String parseGroupBy(String groupByText) {
        String groupBy = normalize(groupByText);
        if (!List.of("department", "category", "supplier", "month").contains(groupBy)) {
            throw new BadRequestException("groupBy must be department, category, supplier, or month");
        }
        return groupBy;
    }

    private String spendSql(String groupBy, String scopeClause) {
        String select;
        String joins = " FROM purchase_orders po "
                + "JOIN purchase_requisitions pr ON pr.id = po.requisition_id ";
        String groupByColumn;
        switch (groupBy) {
            case "department" -> {
                select = "d.code";
                joins += "JOIN departments d ON d.id = pr.department_id ";
                groupByColumn = "d.code";
            }
            case "category" -> {
                select = "c.code";
                joins += "JOIN categories c ON c.id = pr.category_id ";
                groupByColumn = "c.code";
            }
            case "supplier" -> {
                select = "s.supplier_code";
                joins += "JOIN suppliers s ON s.id = po.supplier_id ";
                groupByColumn = "s.supplier_code";
            }
            case "month" -> {
                select = "CONCAT(YEAR(po.order_date), '-', LPAD(MONTH(po.order_date), 2, '0'))";
                groupByColumn = select;
            }
            default -> throw new IllegalStateException("Validated groupBy has an unsupported value");
        }
        return "SELECT " + select + " AS report_key, MIN(pr.department_id) AS department_id, "
                + "COUNT(po.id) AS po_count, "
                + "COALESCE(SUM(po.grand_total), 0) AS total_spend"
                + joins
                + "WHERE po.status <> 'CANCELLED' AND po.order_date BETWEEN ? AND ?"
                + scopeClause
                + " GROUP BY " + groupByColumn
                + (groupBy.equals("month") ? " ORDER BY report_key" : " ORDER BY total_spend DESC");
    }

    private LocalDate fiscalYearStart() {
        LocalDate today = LocalDate.now();
        int startYear = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        return LocalDate.of(startYear, 4, 1);
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BadRequestException("Both from and to dates are required");
        }
        if (from.isAfter(to)) {
            throw new BadRequestException("from date must be on or before to date");
        }
    }

    private BudgetUtilizationReportRow toBudgetRow(Budget budget) {
        BigDecimal utilized = budget.getCommittedAmount().add(budget.getConsumedAmount());
        return new BudgetUtilizationReportRow(
                budget.getDepartment().getCode(),
                budget.getDepartment().getName(),
                money(budget.getAllocatedAmount()),
                money(budget.getCommittedAmount()),
                money(budget.getConsumedAmount()),
                money(budget.getAvailableAmount()),
                money(utilized),
                percentage(utilized, budget.getAllocatedAmount()));
    }

    private ReportTable spendTable(SpendReportResponse report) {
        List<List<Object>> rows = report.rows().stream()
                .map(row -> List.<Object>of(
                        row.key(),
                        row.poCount(),
                        row.totalSpend(),
                        row.budgetAllocated() == null ? "" : row.budgetAllocated(),
                        row.budgetUsedPercent() == null ? "" : row.budgetUsedPercent()))
                .toList();
        return new ReportTable(
                "Spend report (" + report.groupBy() + ", " + report.from() + " to " + report.to() + ")",
                List.of("Group", "Purchase orders", "Total spend (INR)", "Budget allocated (INR)",
                        "Budget used (%)"),
                rows);
    }

    private ReportTable supplierPerformanceTable(SupplierPerformanceReportResponse report) {
        List<List<Object>> rows = report.rows().stream()
                .map(row -> List.<Object>of(
                        row.supplierCode(),
                        row.supplierName(),
                        row.evaluationCount(),
                        row.averageOnTimeScore(),
                        row.averageQualityScore(),
                        row.averagePriceScore(),
                        row.averageOverallScore(),
                        row.latestEvaluationAt()))
                .toList();
        return new ReportTable(
                "Supplier performance report",
                List.of("Supplier code", "Supplier", "Evaluations", "Average on-time score",
                        "Average quality score", "Average price score", "Average overall score",
                        "Latest evaluation"),
                rows);
    }

    private ReportTable budgetTable(BudgetUtilizationReportResponse report) {
        List<List<Object>> rows = report.rows().stream()
                .map(row -> List.<Object>of(
                        row.departmentCode(),
                        row.departmentName(),
                        row.allocatedAmount(),
                        row.committedAmount(),
                        row.consumedAmount(),
                        row.availableAmount(),
                        row.utilizedAmount(),
                        row.utilizationPercent()))
                .toList();
        return new ReportTable(
                "Budget utilization report (" + report.fiscalYear() + ")",
                List.of("Department code", "Department", "Allocated (INR)", "Committed (INR)",
                        "Consumed (INR)", "Available (INR)", "Utilized (INR)", "Utilization (%)"),
                rows);
    }

    private BigDecimal average(long total, long count) {
        return BigDecimal.valueOf(total).divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal percentage(BigDecimal amount, BigDecimal allocated) {
        if (allocated.signum() == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return amount.multiply(BigDecimal.valueOf(100))
                .divide(allocated, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static final class SupplierTotals {
        private final String supplierCode;
        private final String supplierName;
        private long evaluationCount;
        private long onTimeTotal;
        private long qualityTotal;
        private long priceTotal;
        private BigDecimal overallTotal = BigDecimal.ZERO;
        private LocalDateTime latestEvaluationAt;

        private SupplierTotals(String supplierCode, String supplierName) {
            this.supplierCode = supplierCode;
            this.supplierName = supplierName;
        }
    }

    private record ReportTable(String title, List<String> headers, List<List<Object>> rows) {
    }
}
