package com.vidzai.procurement.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Proves the environment works: database is reachable and every
 * table from schema.sql exists. Used by GET /api/system/status.
 */
@Service
public class SystemStatusService {

    /** All 32 tables defined in schema.sql (19 + 3 Milestone 4 + 3 Milestone 5 + 2 settings/delegation + PO chat + returns + 3 RFQ). */
    public static final List<String> EXPECTED_TABLES = List.of(
            "roles", "departments", "users", "user_roles",
            "categories", "suppliers", "supplier_categories",
            "supplier_products", "supplier_users", "otp_codes",
            "approval_rules", "budgets", "purchase_requisitions", "requisition_items", "approval_steps",
            "purchase_orders", "po_items", "po_status_history", "supplier_performance",
            "audit_logs", "notifications",
            "purchase_requests",
            "supplier_exit_requests", "complaints", "invoices",
            "app_settings", "approval_delegations", "po_messages", "goods_returns", "rfqs", "rfq_quotes", "rfq_quote_lines");

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    public SystemStatusService(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> getStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("application", "Enterprise Procurement System");
        status.put("version", "1.0.0");

        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            status.put("database", meta.getDatabaseProductName() + " " + meta.getDatabaseProductVersion());
        } catch (Exception e) {
            status.put("database", "DOWN: " + e.getMessage());
            return status;
        }

        // Row count per table; "MISSING" if schema.sql did not create it.
        Map<String, Object> tables = new LinkedHashMap<>();
        int present = 0;
        for (String table : EXPECTED_TABLES) {
            try {
                Long rows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
                tables.put(table, rows);
                present++;
            } catch (Exception e) {
                tables.put(table, "MISSING");
            }
        }
        status.put("tablesPresent", present + "/" + EXPECTED_TABLES.size());
        status.put("schemaReady", present == EXPECTED_TABLES.size());
        status.put("tables", tables);
        return status;
    }
}