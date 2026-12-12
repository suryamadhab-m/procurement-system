package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.DashboardPurchaseOrderRow;
import com.vidzai.procurement.dto.DashboardSpendRow;
import com.vidzai.procurement.dto.DashboardSupplierSpendRow;
import com.vidzai.procurement.dto.DashboardSummaryResponse;
import com.vidzai.procurement.dto.PendingApprovalResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.ForbiddenActionException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardSummaryService {

    private final JdbcTemplate jdbcTemplate;
    private final UserAccessService userAccessService;
    private final ApprovalService approvalService;
    private final BudgetService budgetService;

    public DashboardSummaryService(JdbcTemplate jdbcTemplate,
                                   UserAccessService userAccessService,
                                   ApprovalService approvalService,
                                   BudgetService budgetService) {
        this.jdbcTemplate = jdbcTemplate;
        this.userAccessService = userAccessService;
        this.approvalService = approvalService;
        this.budgetService = budgetService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(Long userId) {
        User user = userAccessService.requireUser(userId);
        LocalDate today = LocalDate.now();
        int fiscalStartYear = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        LocalDate fiscalYearStart = LocalDate.of(fiscalStartYear, 4, 1);
        LocalDate fiscalYearEnd = fiscalYearStart.plusYears(1).minusDays(1);
        String fiscalYear = budgetService.currentFiscalYear();

        List<PendingApprovalResponse> pending = approvalService.pendingFor(userId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dueSoonLimit = now.plusHours(24);
        long dueSoon = pending.stream()
                .map(PendingApprovalResponse::getDueAt)
                .filter(dueAt -> dueAt != null && !dueAt.isBefore(now) && !dueAt.isAfter(dueSoonLimit))
                .count();

        // Employees see only their own requisitions. They have no access to company-wide
        // or department-wide PO, spend, or budget data, so those fields return zero/empty
        // rather than querying data the employee is not permitted to see.
        if (isEmployeeOnly(user)) {
            return new DashboardSummaryResponse(
                    fiscalYear,
                    requisitionsByStatus(user, userId),
                    pending.size(),
                    dueSoon,
                    emptyPoStatusMap(),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    List.of(),
                    List.of(),
                    List.of(),
                    null);
        }

        Long departmentScope = departmentScope(user);
        BudgetTotals budgetTotals = budgetTotals(fiscalYear, departmentScope);
        return new DashboardSummaryResponse(
                fiscalYear,
                requisitionsByStatus(user, userId),
                pending.size(),
                dueSoon,
                purchaseOrdersByStatus(departmentScope),
                spendThisYear(fiscalYearStart, fiscalYearEnd, departmentScope),
                budgetUsedPercent(budgetTotals),
                budgetAvailable(budgetTotals),
                spendByDepartment(fiscalYearStart, fiscalYearEnd, departmentScope),
                topSuppliers(fiscalYearStart, fiscalYearEnd, departmentScope),
                recentPurchaseOrders(departmentScope),
                nextDeliveryDue(today, departmentScope));
    }

    private Map<String, Long> requisitionsByStatus(User user, Long userId) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (RequisitionStatus status : RequisitionStatus.values()) {
            counts.put(status.name(), 0L);
        }

        String sql = "SELECT status, COUNT(*) AS status_count FROM purchase_requisitions";
        List<Object> parameters = new ArrayList<>();
        if (hasGlobalProcurementAccess(user)) {
            sql += " GROUP BY status";
        } else if (user.hasRole("MANAGER")) {
            if (user.getDepartment() == null) {
                throw new ForbiddenActionException("Manager must be assigned to a department to view dashboard data");
            }
            sql += " WHERE department_id = ? GROUP BY status";
            parameters.add(user.getDepartment().getId());
        } else {
            sql += " WHERE requester_id = ? GROUP BY status";
            parameters.add(userId);
        }

        jdbcTemplate.query(sql, (RowCallbackHandler) resultSet -> counts.put(
                resultSet.getString("status"), resultSet.getLong("status_count")), parameters.toArray());
        return counts;
    }

    private Map<String, Long> purchaseOrdersByStatus(Long departmentScope) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (PoStatus status : PoStatus.values()) {
            counts.put(status.name(), 0L);
        }
        String scopeClause = departmentScope == null ? "" : " WHERE pr.department_id = ?";
        String sql = "SELECT po.status, COUNT(*) AS status_count "
                + "FROM purchase_orders po JOIN purchase_requisitions pr ON pr.id = po.requisition_id"
                + scopeClause + " GROUP BY po.status";
        if (departmentScope == null) {
            jdbcTemplate.query(sql, (RowCallbackHandler) resultSet -> counts.put(
                    resultSet.getString("status"), resultSet.getLong("status_count")));
        } else {
            jdbcTemplate.query(sql, (RowCallbackHandler) resultSet -> counts.put(
                    resultSet.getString("status"), resultSet.getLong("status_count")), departmentScope);
        }
        return counts;
    }

    private BigDecimal spendThisYear(LocalDate from, LocalDate to, Long departmentScope) {
        String scopeClause = departmentScope == null ? "" : " AND pr.department_id = ?";
        String sql = "SELECT COALESCE(SUM(po.grand_total), 0) "
                + "FROM purchase_orders po JOIN purchase_requisitions pr ON pr.id = po.requisition_id "
                + "WHERE po.status <> 'CANCELLED' AND po.order_date BETWEEN ? AND ?" + scopeClause;
        BigDecimal spend = departmentScope == null
                ? jdbcTemplate.queryForObject(sql, BigDecimal.class, from, to)
                : jdbcTemplate.queryForObject(sql, BigDecimal.class, from, to, departmentScope);
        return money(spend);
    }

    private BigDecimal budgetUsedPercent(BudgetTotals totals) {
        if (totals.allocated().signum() == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return totals.used().multiply(BigDecimal.valueOf(100))
                .divide(totals.allocated(), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal budgetAvailable(BudgetTotals totals) {
        return money(totals.allocated().subtract(totals.used()));
    }

    private BudgetTotals budgetTotals(String fiscalYear, Long departmentScope) {
        String scopeClause = departmentScope == null ? "" : " AND department_id = ?";
        String sql = "SELECT COALESCE(SUM(allocated_amount), 0) AS allocated, "
                + "COALESCE(SUM(committed_amount + consumed_amount), 0) AS used "
                + "FROM budgets WHERE fiscal_year = ?" + scopeClause;
        return departmentScope == null
                ? jdbcTemplate.queryForObject(sql, (resultSet, rowNumber) ->
                new BudgetTotals(resultSet.getBigDecimal("allocated"), resultSet.getBigDecimal("used")), fiscalYear)
                : jdbcTemplate.queryForObject(sql, (resultSet, rowNumber) ->
                new BudgetTotals(resultSet.getBigDecimal("allocated"), resultSet.getBigDecimal("used")),
                fiscalYear, departmentScope);
    }

    private List<DashboardSpendRow> spendByDepartment(
            LocalDate from, LocalDate to, Long departmentScope) {
        String scopeClause = departmentScope == null ? "" : " AND pr.department_id = ?";
        String sql = "SELECT d.code AS department_code, COUNT(po.id) AS po_count, "
                + "COALESCE(SUM(po.grand_total), 0) AS total_spend "
                + "FROM purchase_orders po "
                + "JOIN purchase_requisitions pr ON pr.id = po.requisition_id "
                + "JOIN departments d ON d.id = pr.department_id "
                + "WHERE po.status <> 'CANCELLED' AND po.order_date BETWEEN ? AND ?" + scopeClause
                + " GROUP BY d.code ORDER BY total_spend DESC";
        return departmentScope == null
                ? jdbcTemplate.query(sql, (resultSet, rowNumber) -> new DashboardSpendRow(
                resultSet.getString("department_code"),
                resultSet.getLong("po_count"),
                money(resultSet.getBigDecimal("total_spend"))), from, to)
                : jdbcTemplate.query(sql, (resultSet, rowNumber) -> new DashboardSpendRow(
                resultSet.getString("department_code"),
                resultSet.getLong("po_count"),
                money(resultSet.getBigDecimal("total_spend"))), from, to, departmentScope);
    }

    private List<DashboardSupplierSpendRow> topSuppliers(
            LocalDate from, LocalDate to, Long departmentScope) {
        String scopeClause = departmentScope == null ? "" : " AND pr.department_id = ?";
        String sql = "SELECT s.supplier_code, s.legal_name, COUNT(po.id) AS po_count, "
                + "COALESCE(SUM(po.grand_total), 0) AS total_spend "
                + "FROM purchase_orders po "
                + "JOIN purchase_requisitions pr ON pr.id = po.requisition_id "
                + "JOIN suppliers s ON s.id = po.supplier_id "
                + "WHERE po.status <> 'CANCELLED' AND po.order_date BETWEEN ? AND ?" + scopeClause
                + " GROUP BY s.supplier_code, s.legal_name ORDER BY total_spend DESC LIMIT 5";
        return departmentScope == null
                ? jdbcTemplate.query(sql, (resultSet, rowNumber) -> new DashboardSupplierSpendRow(
                resultSet.getString("supplier_code"),
                resultSet.getString("legal_name"),
                resultSet.getLong("po_count"),
                money(resultSet.getBigDecimal("total_spend"))), from, to)
                : jdbcTemplate.query(sql, (resultSet, rowNumber) -> new DashboardSupplierSpendRow(
                resultSet.getString("supplier_code"),
                resultSet.getString("legal_name"),
                resultSet.getLong("po_count"),
                money(resultSet.getBigDecimal("total_spend"))), from, to, departmentScope);
    }

    private List<DashboardPurchaseOrderRow> recentPurchaseOrders(Long departmentScope) {
        String scopeClause = departmentScope == null ? "" : " WHERE pr.department_id = ?";
        String sql = purchaseOrderSelect() + scopeClause + " ORDER BY po.created_at DESC LIMIT 5";
        return departmentScope == null
                ? jdbcTemplate.query(sql, this::purchaseOrderRow)
                : jdbcTemplate.query(sql, this::purchaseOrderRow, departmentScope);
    }

    private DashboardPurchaseOrderRow nextDeliveryDue(LocalDate today, Long departmentScope) {
        String scopeClause = departmentScope == null ? "" : " AND pr.department_id = ?";
        String sql = purchaseOrderSelect()
                + " WHERE po.expected_delivery_date >= ? "
                + "AND po.status NOT IN ('DELIVERED', 'CLOSED', 'CANCELLED')" + scopeClause
                + " ORDER BY po.expected_delivery_date ASC, po.created_at ASC LIMIT 1";
        List<DashboardPurchaseOrderRow> deliveries = departmentScope == null
                ? jdbcTemplate.query(sql, this::purchaseOrderRow, today)
                : jdbcTemplate.query(sql, this::purchaseOrderRow, today, departmentScope);
        return deliveries.isEmpty() ? null : deliveries.get(0);
    }

    private String purchaseOrderSelect() {
        return "SELECT po.id, po.po_number, pr.pr_number, s.legal_name AS supplier_name, "
                + "po.status, po.grand_total, po.order_date, po.expected_delivery_date "
                + "FROM purchase_orders po "
                + "JOIN purchase_requisitions pr ON pr.id = po.requisition_id "
                + "JOIN suppliers s ON s.id = po.supplier_id";
    }

    private DashboardPurchaseOrderRow purchaseOrderRow(java.sql.ResultSet resultSet, int rowNumber)
            throws java.sql.SQLException {
        Date expectedDeliveryDate = resultSet.getDate("expected_delivery_date");
        return new DashboardPurchaseOrderRow(
                resultSet.getLong("id"),
                resultSet.getString("po_number"),
                resultSet.getString("pr_number"),
                resultSet.getString("supplier_name"),
                resultSet.getString("status"),
                money(resultSet.getBigDecimal("grand_total")),
                resultSet.getDate("order_date").toLocalDate(),
                expectedDeliveryDate == null ? null : expectedDeliveryDate.toLocalDate());
    }

    /** True when the user holds only the EMPLOYEE role (no management or staff access). */
    private boolean isEmployeeOnly(User user) {
        return user.hasRole("EMPLOYEE")
                && !user.hasRole("MANAGER")
                && !user.hasRole("PROCUREMENT_OFFICER")
                && !user.hasRole("FINANCE")
                && !user.hasRole("ADMIN");
    }

    /** Zero-count map across all PO statuses, used in the Employee-restricted response. */
    private Map<String, Long> emptyPoStatusMap() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (PoStatus status : PoStatus.values()) {
            counts.put(status.name(), 0L);
        }
        return counts;
    }

    private Long departmentScope(User user) {
        if (!user.hasRole("MANAGER") || hasGlobalProcurementAccess(user)) {
            return null;
        }
        if (user.getDepartment() == null) {
            throw new ForbiddenActionException("Manager must be assigned to a department to view dashboard data");
        }
        return user.getDepartment().getId();
    }

    private boolean hasGlobalProcurementAccess(User user) {
        return user.hasRole("PROCUREMENT_OFFICER")
                || user.hasRole("FINANCE")
                || user.hasRole("ADMIN");
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private record BudgetTotals(BigDecimal allocated, BigDecimal used) {
    }
}
