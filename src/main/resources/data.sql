-- =====================================================================
--  Master / seed data. INSERT IGNORE skips rows that already exist,
--  so this runs safely on every restart.
-- =====================================================================

-- Roles (who can do what is described in docs/Workflow-Architecture.md)
INSERT IGNORE INTO roles (name, description) VALUES
 ('EMPLOYEE',            'Raises purchase requisitions'),
 ('MANAGER',             'Level-1 approver for own department'),
 ('PROCUREMENT_OFFICER', 'Level-2 review, supplier management, PO creation'),
 ('FINANCE',             'Level-3 approver, budget control'),
 ('ADMIN',               'System configuration, users, approval rules');

-- Departments
INSERT IGNORE INTO departments (code, name, cost_center) VALUES
 ('IT',  'Information Technology', 'CC-100'),
 ('HR',  'Human Resources',        'CC-200'),
 ('FIN', 'Finance',                'CC-300'),
 ('OPS', 'Operations',             'CC-400'),
 ('ADM', 'Administration',         'CC-500');

-- Top-level procurement categories
INSERT IGNORE INTO categories (code, name, description) VALUES
 ('IT_HW',    'IT Hardware',     'Laptops, servers, peripherals'),
 ('IT_SW',    'Software',        'Licences and subscriptions'),
 ('OFFICE',   'Office Supplies', 'Stationery and consumables'),
 ('FURN',     'Furniture',       'Desks, chairs, storage'),
 ('SERVICES', 'Services',        'Consulting, maintenance, facility services');

-- Approval hierarchy (matches the mentor flow: Manager -> Procurement Review -> Finance)
--   Level 1 Manager      : every requisition
--   Level 2 Procurement  : every requisition
--   Level 3 Finance      : only requisitions >= Rs 1,00,000
INSERT IGNORE INTO approval_rules (rule_name, min_amount, max_amount, approval_level, approver_role_id, sla_hours)
SELECT 'L1 - Manager approval (all amounts)', 0, NULL, 1, id, 48 FROM roles WHERE name = 'MANAGER';

INSERT IGNORE INTO approval_rules (rule_name, min_amount, max_amount, approval_level, approver_role_id, sla_hours)
SELECT 'L2 - Procurement review (all amounts)', 0, NULL, 2, id, 48 FROM roles WHERE name = 'PROCUREMENT_OFFICER';

INSERT IGNORE INTO approval_rules (rule_name, min_amount, max_amount, approval_level, approver_role_id, sla_hours)
SELECT 'L3 - Finance approval (>= 1 lakh)', 100000, NULL, 3, id, 72 FROM roles WHERE name = 'FINANCE';

-- FY 2026-27 department budgets
INSERT IGNORE INTO budgets (department_id, fiscal_year, allocated_amount)
SELECT id, '2026-27', 5000000 FROM departments WHERE code = 'IT';
INSERT IGNORE INTO budgets (department_id, fiscal_year, allocated_amount)
SELECT id, '2026-27', 1000000 FROM departments WHERE code = 'HR';
INSERT IGNORE INTO budgets (department_id, fiscal_year, allocated_amount)
SELECT id, '2026-27', 1500000 FROM departments WHERE code = 'FIN';
INSERT IGNORE INTO budgets (department_id, fiscal_year, allocated_amount)
SELECT id, '2026-27', 3000000 FROM departments WHERE code = 'OPS';
INSERT IGNORE INTO budgets (department_id, fiscal_year, allocated_amount)
SELECT id, '2026-27', 800000 FROM departments WHERE code = 'ADM';
