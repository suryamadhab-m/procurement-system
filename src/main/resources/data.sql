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


-- =====================================================================
--  Milestone 2 sample data (FAKE demo users and suppliers for testing).
--  password_hash 'NOT_SET' is a placeholder: real login comes in Milestone 4.
--  On a fresh database the user IDs are 1-7 (see the guide, Appendix A).
-- =====================================================================

-- Managers and approvers first (employees point to their manager)
INSERT IGNORE INTO users (employee_code, full_name, email, password_hash, phone, department_id)
SELECT 'MGR-001', 'Anita Rao', 'anita.rao@demo.local', 'NOT_SET', '9000000101', id FROM departments WHERE code = 'IT';
INSERT IGNORE INTO users (employee_code, full_name, email, password_hash, phone, department_id)
SELECT 'MGR-002', 'Karan Mehta', 'karan.mehta@demo.local', 'NOT_SET', '9000000102', id FROM departments WHERE code = 'HR';
INSERT IGNORE INTO users (employee_code, full_name, email, password_hash, phone, department_id)
SELECT 'PRO-001', 'Vikram Das', 'vikram.das@demo.local', 'NOT_SET', '9000000103', id FROM departments WHERE code = 'OPS';
INSERT IGNORE INTO users (employee_code, full_name, email, password_hash, phone, department_id)
SELECT 'FIN-001', 'Neha Gupta', 'neha.gupta@demo.local', 'NOT_SET', '9000000104', id FROM departments WHERE code = 'FIN';
INSERT IGNORE INTO users (employee_code, full_name, email, password_hash, phone, department_id)
SELECT 'ADM-001', 'System Admin', 'admin@demo.local', 'NOT_SET', '9000000105', id FROM departments WHERE code = 'ADM';

-- Employees, each linked to their reporting manager (level-1 approver)
INSERT IGNORE INTO users (employee_code, full_name, email, password_hash, phone, department_id, manager_id)
SELECT 'EMP-001', 'Rahul Sharma', 'rahul.sharma@demo.local', 'NOT_SET', '9000000106', d.id, m.id
FROM departments d, users m WHERE d.code = 'IT' AND m.employee_code = 'MGR-001';
INSERT IGNORE INTO users (employee_code, full_name, email, password_hash, phone, department_id, manager_id)
SELECT 'EMP-002', 'Priya Nair', 'priya.nair@demo.local', 'NOT_SET', '9000000107', d.id, m.id
FROM departments d, users m WHERE d.code = 'HR' AND m.employee_code = 'MGR-002';

-- Roles for each user
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r WHERE u.employee_code = 'MGR-001' AND r.name = 'MANAGER';
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r WHERE u.employee_code = 'MGR-002' AND r.name = 'MANAGER';
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r WHERE u.employee_code = 'PRO-001' AND r.name = 'PROCUREMENT_OFFICER';
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r WHERE u.employee_code = 'FIN-001' AND r.name = 'FINANCE';
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r WHERE u.employee_code = 'ADM-001' AND r.name = 'ADMIN';
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r WHERE u.employee_code = 'EMP-001' AND r.name = 'EMPLOYEE';
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r WHERE u.employee_code = 'EMP-002' AND r.name = 'EMPLOYEE';

-- Sample suppliers (fictional companies). 3 ACTIVE, 1 waiting for verification.
INSERT IGNORE INTO suppliers (supplier_code, legal_name, contact_person, email, phone, gst_number, pan_number,
                              address_line, city, state, payment_terms, status, rating, registered_by, verified_by, verified_at)
SELECT 'SUP-0001', 'Apex IT Solutions Pvt Ltd', 'Sanjay Mohanty', 'sales@apexit.demo.local', '9000000201',
       '21AABCA1234F1Z5', 'AABCA1234F', 'Plot 12, Patia', 'Bhubaneswar', 'Odisha', 'NET_30', 'ACTIVE', 4.50,
       u.id, u.id, CURRENT_TIMESTAMP FROM users u WHERE u.employee_code = 'PRO-001';
INSERT IGNORE INTO suppliers (supplier_code, legal_name, contact_person, email, phone, gst_number, pan_number,
                              address_line, city, state, payment_terms, status, rating, registered_by, verified_by, verified_at)
SELECT 'SUP-0002', 'Kalinga Office Mart', 'Rekha Swain', 'orders@kalingaoffice.demo.local', '9000000202',
       '21AAFCK5678K1Z2', 'AAFCK5678K', 'Link Road', 'Cuttack', 'Odisha', 'NET_15', 'ACTIVE', 4.20,
       u.id, u.id, CURRENT_TIMESTAMP FROM users u WHERE u.employee_code = 'PRO-001';
INSERT IGNORE INTO suppliers (supplier_code, legal_name, contact_person, email, phone, gst_number, pan_number,
                              address_line, city, state, payment_terms, status, rating, registered_by, verified_by, verified_at)
SELECT 'SUP-0003', 'Eastern Facility Services LLP', 'Amit Behera', 'contact@easternfs.demo.local', '9000000203',
       '21AAKFE9012M1Z8', 'AAKFE9012M', 'Saheed Nagar', 'Bhubaneswar', 'Odisha', 'NET_45', 'ACTIVE', 3.90,
       u.id, u.id, CURRENT_TIMESTAMP FROM users u WHERE u.employee_code = 'PRO-001';
INSERT IGNORE INTO suppliers (supplier_code, legal_name, contact_person, email, phone, gst_number, pan_number,
                              address_line, city, state, payment_terms, status, registered_by)
SELECT 'SUP-0004', 'NovaTech Systems', 'Deepak Rao', 'hello@novatech.demo.local', '9000000204',
       '29AAGCN3456P1Z4', 'AAGCN3456P', 'Whitefield', 'Bengaluru', 'Karnataka', 'NET_30', 'PENDING_VERIFICATION',
       u.id FROM users u WHERE u.employee_code = 'PRO-001';

-- Which categories each supplier serves
INSERT IGNORE INTO supplier_categories (supplier_id, category_id)
SELECT s.id, c.id FROM suppliers s, categories c WHERE s.supplier_code = 'SUP-0001' AND c.code IN ('IT_HW', 'IT_SW');
INSERT IGNORE INTO supplier_categories (supplier_id, category_id)
SELECT s.id, c.id FROM suppliers s, categories c WHERE s.supplier_code = 'SUP-0002' AND c.code IN ('OFFICE', 'FURN');
INSERT IGNORE INTO supplier_categories (supplier_id, category_id)
SELECT s.id, c.id FROM suppliers s, categories c WHERE s.supplier_code = 'SUP-0003' AND c.code = 'SERVICES';
INSERT IGNORE INTO supplier_categories (supplier_id, category_id)
SELECT s.id, c.id FROM suppliers s, categories c WHERE s.supplier_code = 'SUP-0004' AND c.code = 'IT_HW';

-- ===== Milestone 4: automation and supplier portal (FAKE demo data) =====
INSERT IGNORE INTO roles (name, description)
VALUES ('SUPPLIER', 'Supplier portal user: sees and updates own orders');

-- A second IT hardware supplier, so automatic selection has two to compare
INSERT IGNORE INTO suppliers (supplier_code, legal_name, contact_person, email, phone, gst_number,
       pan_number, address_line, city, state, payment_terms, status, rating, registered_by,
       verified_by, verified_at)
SELECT 'SUP-0005', 'Zenith Electronics Pvt Ltd', 'Rohit Panda', 'sales@zenith.demo.local',
       '9000000205', '21AACCZ3456P1Z4', 'AACCZ3456P', 'Unit 4, Mancheswar', 'Bhubaneswar',
       'Odisha', 'NET_30',
       'ACTIVE', 4.10, u.id, u.id, CURRENT_TIMESTAMP FROM users u WHERE u.employee_code = 'PRO-001';
INSERT IGNORE INTO supplier_categories (supplier_id, category_id)
SELECT s.id, c.id FROM suppliers s, categories c
WHERE s.supplier_code = 'SUP-0005' AND c.code = 'IT_HW';

-- Catalog: supplier, category, item, price, stock, lead time (days)
INSERT IGNORE INTO supplier_products (supplier_id, category_id, item_name, unit_price, available_qty,
       lead_time_days)
SELECT s.id, c.id, x.item, x.price, x.qty, x.lead_days
FROM (SELECT 'SUP-0001' code, 'IT_HW' cat, 'Laptop' item, 52000.00 price, 20 qty, 5 lead_days
      UNION ALL SELECT 'SUP-0001', 'IT_HW', 'Monitor', 12500.00, 30, 3
      UNION ALL SELECT 'SUP-0001', 'IT_HW', 'Keyboard and mouse set', 1800.00, 100, 2
      UNION ALL SELECT 'SUP-0005', 'IT_HW', 'Laptop', 48500.00, 8, 7
      UNION ALL SELECT 'SUP-0005', 'IT_HW', 'Monitor', 11900.00, 15, 4
      UNION ALL SELECT 'SUP-0002', 'FURN', 'Office chair', 6500.00, 40, 6
      UNION ALL SELECT 'SUP-0002', 'OFFICE', 'A4 paper ream', 280.00, 500, 2) x
JOIN suppliers s ON s.supplier_code = x.code
JOIN categories c ON c.code = x.cat;

-- One portal login per supplier (same email as the supplier record)
INSERT IGNORE INTO users (employee_code, full_name, email, password_hash, phone) VALUES
 ('SUPU-001', 'Sanjay Mohanty (Apex IT)', 'sales@apexit.demo.local', 'NOT_SET', '9000000201'),
 ('SUPU-002', 'Rekha Swain (Kalinga Office)', 'orders@kalingaoffice.demo.local', 'NOT_SET',
  '9000000202'),
 ('SUPU-003', 'Rohit Panda (Zenith)', 'sales@zenith.demo.local', 'NOT_SET', '9000000205');
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r WHERE u.employee_code LIKE 'SUPU-%' AND r.name = 'SUPPLIER';
INSERT IGNORE INTO supplier_users (user_id, supplier_id)
SELECT u.id, s.id FROM users u JOIN suppliers s ON s.email = u.email
WHERE u.employee_code LIKE 'SUPU-%';

-- Milestone 4: demo password Demo@123 for every seeded demo user (FAKE data only)
UPDATE users SET password_hash = '$2a$10$Sq0UQWvFRovimvC56vQfyOeNB9nhrJjdkN3wN6beH4.Z5H7OxjiTi'
 WHERE password_hash = 'NOT_SET';

-- Admin settings: supplier scoring weights (must add up to 100), automatic escalation,
-- and the rating (out of 5) below which Admin is asked to review a supplier
INSERT IGNORE INTO app_settings (setting_key, setting_value) VALUES
 ('SELECTION_WEIGHT_PRICE', '40'),
 ('SELECTION_WEIGHT_RATING', '30'),
 ('SELECTION_WEIGHT_ONTIME', '20'),
 ('SELECTION_WEIGHT_DELIVERY', '10'),
 ('ESCALATION_ENABLED', 'true'),
 ('SUPPLIER_REVIEW_RATING', '2.5');
