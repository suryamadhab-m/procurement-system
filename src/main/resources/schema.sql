-- =====================================================================
--  Enterprise Procurement System - Database Schema (MySQL 8)
--  Milestone 1 deliverable: procurement database schema
--
--  19 tables in 6 groups:
--    A. Users & organisation : roles, departments, users, user_roles
--    B. Master data (Mod 1)  : categories, suppliers, supplier_categories
--    C. Workflow (Mod 2)     : approval_rules, budgets, purchase_requisitions,
--                              requisition_items, approval_steps
--    D. Purchase orders (M3) : purchase_orders, po_items, po_status_history,
--                              supplier_performance
--    E. Audit & alerts (M5)  : audit_logs, notifications
--    F. Purchase Request module (weekend assignment): purchase_requests
--
--  Status columns use VARCHAR + CHECK (not MySQL ENUM) so that Java enums
--  map cleanly with @Enumerated(EnumType.STRING).
--  Every statement is idempotent (IF NOT EXISTS) so the app can restart safely.
-- =====================================================================

-- ---------------------------------------------------------------------
-- A. USERS & ORGANISATION
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS roles (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(50)  NOT NULL UNIQUE,      -- EMPLOYEE, MANAGER, PROCUREMENT_OFFICER, FINANCE, ADMIN
    description VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS departments (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(20)  NOT NULL UNIQUE,      -- e.g. IT, HR, FIN
    name        VARCHAR(100) NOT NULL,
    cost_center VARCHAR(30),
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS users (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    employee_code VARCHAR(30)  NOT NULL UNIQUE,
    full_name     VARCHAR(120) NOT NULL,
    email         VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,           -- BCrypt hash (Milestone 4)
    phone         VARCHAR(20),
    department_id BIGINT,
    manager_id    BIGINT,                          -- reporting manager -> level-1 approver
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_users_department FOREIGN KEY (department_id) REFERENCES departments (id),
    CONSTRAINT fk_users_manager    FOREIGN KEY (manager_id)    REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id)
);

-- ---------------------------------------------------------------------
-- B. PROCUREMENT MASTER DATA (Module 1)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS categories (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(30)  NOT NULL UNIQUE,
    name        VARCHAR(100) NOT NULL,
    parent_id   BIGINT,                            -- category hierarchy (e.g. IT Hardware > Laptops)
    description VARCHAR(255),
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_categories_parent FOREIGN KEY (parent_id) REFERENCES categories (id)
);

CREATE TABLE IF NOT EXISTS suppliers (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    supplier_code  VARCHAR(30)  NOT NULL UNIQUE,   -- e.g. SUP-0001
    legal_name     VARCHAR(150) NOT NULL,
    contact_person VARCHAR(120),
    email          VARCHAR(150) NOT NULL,
    phone          VARCHAR(20),
    gst_number     VARCHAR(15)  UNIQUE,
    pan_number     VARCHAR(10),
    address_line   VARCHAR(255),
    city           VARCHAR(80),
    state          VARCHAR(80),
    country        VARCHAR(80)  NOT NULL DEFAULT 'India',
    payment_terms  VARCHAR(50),                    -- e.g. NET_30
    status         VARCHAR(30)  NOT NULL DEFAULT 'PENDING_VERIFICATION',
    rating         DECIMAL(3,2),                   -- rolling average of supplier_performance (0.00 - 5.00)
    registered_by  BIGINT,
    verified_by    BIGINT,
    verified_at    TIMESTAMP    NULL,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_suppliers_status CHECK (status IN ('PENDING_VERIFICATION','ACTIVE','SUSPENDED','BLACKLISTED','INACTIVE')),
    CONSTRAINT fk_suppliers_registered_by FOREIGN KEY (registered_by) REFERENCES users (id),
    CONSTRAINT fk_suppliers_verified_by   FOREIGN KEY (verified_by)   REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS supplier_categories (
    supplier_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    PRIMARY KEY (supplier_id, category_id),
    CONSTRAINT fk_sc_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (id) ON DELETE CASCADE,
    CONSTRAINT fk_sc_category FOREIGN KEY (category_id) REFERENCES categories (id)
);


-- What each supplier sells: price, stock and delivery time (used by automatic selection, M4)
CREATE TABLE IF NOT EXISTS supplier_products (
    id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    supplier_id    BIGINT        NOT NULL,
    category_id    BIGINT        NOT NULL,
    item_name      VARCHAR(150)  NOT NULL,
    unit           VARCHAR(20)   NOT NULL DEFAULT 'NOS',
    unit_price     DECIMAL(15,2) NOT NULL,
    available_qty  DECIMAL(12,2) NOT NULL DEFAULT 0,
    lead_time_days INT           NOT NULL DEFAULT 7,
    is_active      BOOLEAN       NOT NULL DEFAULT TRUE,
    updated_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_supplier_item UNIQUE (supplier_id, item_name),
    CONSTRAINT chk_sprod CHECK (unit_price > 0 AND available_qty >= 0 AND lead_time_days >= 1),
    CONSTRAINT fk_sprod_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (id),
    CONSTRAINT fk_sprod_category FOREIGN KEY (category_id) REFERENCES categories (id)
);

-- Which user accounts belong to which supplier (supplier portal logins, M4)
CREATE TABLE IF NOT EXISTS supplier_users (
    user_id     BIGINT NOT NULL PRIMARY KEY,
    supplier_id BIGINT NOT NULL,
    CONSTRAINT fk_su_user     FOREIGN KEY (user_id)     REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_su_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (id)
);

-- One-time codes for sign-in and password reset (stored hashed, never as plain text, M4)
CREATE TABLE IF NOT EXISTS otp_codes (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    challenge_id VARCHAR(36)  NOT NULL,
    user_id      BIGINT       NOT NULL,
    purpose      VARCHAR(10)  NOT NULL,
    code_hash    VARCHAR(100) NOT NULL,
    expires_at   TIMESTAMP    NOT NULL,
    attempts     INT          NOT NULL DEFAULT 0,
    used         BOOLEAN      NOT NULL DEFAULT FALSE,
    last_sent_at TIMESTAMP    NOT NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_otp_challenge UNIQUE (challenge_id),
    CONSTRAINT chk_otp_purpose CHECK (purpose IN ('LOGIN','RESET')),
    CONSTRAINT fk_otp_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- ---------------------------------------------------------------------
-- C. WORKFLOW AUTOMATION (Module 2)
-- ---------------------------------------------------------------------
-- Configurable approval hierarchy: a requisition needs every active rule whose
-- amount range covers its total (and whose department/category match or are NULL = "all").
CREATE TABLE IF NOT EXISTS approval_rules (
    id               BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rule_name        VARCHAR(100)  NOT NULL UNIQUE,
    department_id    BIGINT,                       -- NULL = applies to all departments
    category_id      BIGINT,                       -- NULL = applies to all categories
    min_amount       DECIMAL(15,2) NOT NULL DEFAULT 0,
    max_amount       DECIMAL(15,2),                -- NULL = no upper limit
    approval_level   INT           NOT NULL,       -- 1 = Manager, 2 = Procurement, 3 = Finance
    approver_role_id BIGINT        NOT NULL,
    sla_hours        INT           NOT NULL DEFAULT 48,  -- escalate if not acted on within this time
    is_active        BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_rules_amount CHECK (max_amount IS NULL OR max_amount >= min_amount),
    CONSTRAINT fk_rules_department FOREIGN KEY (department_id)    REFERENCES departments (id),
    CONSTRAINT fk_rules_category   FOREIGN KEY (category_id)      REFERENCES categories (id),
    CONSTRAINT fk_rules_role       FOREIGN KEY (approver_role_id) REFERENCES roles (id)
);

CREATE TABLE IF NOT EXISTS budgets (
    id               BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    department_id    BIGINT        NOT NULL,
    fiscal_year      VARCHAR(9)    NOT NULL,       -- e.g. 2026-27
    allocated_amount DECIMAL(15,2) NOT NULL,
    committed_amount DECIMAL(15,2) NOT NULL DEFAULT 0,  -- approved PRs / open POs
    consumed_amount  DECIMAL(15,2) NOT NULL DEFAULT 0,  -- delivered & closed POs
    CONSTRAINT uq_budget_dept_year UNIQUE (department_id, fiscal_year),
    CONSTRAINT fk_budgets_department FOREIGN KEY (department_id) REFERENCES departments (id)
);

CREATE TABLE IF NOT EXISTS purchase_requisitions (
    id                     BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    pr_number              VARCHAR(30)   NOT NULL UNIQUE,   -- e.g. PR-2026-00001
    title                  VARCHAR(200)  NOT NULL,
    justification          TEXT,
    requester_id           BIGINT        NOT NULL,
    department_id          BIGINT        NOT NULL,
    category_id            BIGINT        NOT NULL,
    total_amount           DECIMAL(15,2) NOT NULL DEFAULT 0,
    currency               CHAR(3)       NOT NULL DEFAULT 'INR',
    priority               VARCHAR(10)   NOT NULL DEFAULT 'MEDIUM',
    status                 VARCHAR(30)   NOT NULL DEFAULT 'DRAFT',
    current_approval_level INT,                    -- level currently waiting for action
    needed_by              DATE,
    submitted_at           TIMESTAMP     NULL,
    closed_at              TIMESTAMP     NULL,     -- approved / rejected / cancelled time
    created_at             TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at             TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_pr_priority CHECK (priority IN ('LOW','MEDIUM','HIGH','URGENT')),
    CONSTRAINT chk_pr_status   CHECK (status IN ('DRAFT','SUBMITTED','PENDING_MANAGER','PENDING_PROCUREMENT',
                                                 'PENDING_FINANCE','APPROVED','REJECTED','RETURNED',
                                                 'CANCELLED','CONVERTED_TO_PO')),
    CONSTRAINT fk_pr_requester  FOREIGN KEY (requester_id)  REFERENCES users (id),
    CONSTRAINT fk_pr_department FOREIGN KEY (department_id) REFERENCES departments (id),
    CONSTRAINT fk_pr_category   FOREIGN KEY (category_id)   REFERENCES categories (id)
);

CREATE TABLE IF NOT EXISTS requisition_items (
    id                    BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    requisition_id        BIGINT        NOT NULL,
    item_name             VARCHAR(150)  NOT NULL,
    specification         VARCHAR(500),
    quantity              DECIMAL(12,2) NOT NULL,
    unit                  VARCHAR(20)   NOT NULL DEFAULT 'NOS',
    estimated_unit_price  DECIMAL(15,2) NOT NULL,
    line_total            DECIMAL(15,2) NOT NULL,  -- quantity * estimated_unit_price
    preferred_supplier_id BIGINT,
    CONSTRAINT chk_ri_quantity CHECK (quantity > 0),
    CONSTRAINT fk_ri_requisition FOREIGN KEY (requisition_id)        REFERENCES purchase_requisitions (id) ON DELETE CASCADE,
    CONSTRAINT fk_ri_supplier    FOREIGN KEY (preferred_supplier_id) REFERENCES suppliers (id)
);

-- One row per approval level per requisition. Serves as both the
-- "pending approvals" queue (status = PENDING) and the approval history.
CREATE TABLE IF NOT EXISTS approval_steps (
    id               BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    requisition_id   BIGINT      NOT NULL,
    approval_level   INT         NOT NULL,
    approver_role_id BIGINT      NOT NULL,
    assigned_to      BIGINT,                       -- specific user (e.g. manager of the requester), NULL = anyone with the role
    status           VARCHAR(20) NOT NULL DEFAULT 'WAITING',
    comments         VARCHAR(500),                 -- mandatory for REJECTED / RETURNED (enforced in service layer)
    due_at           TIMESTAMP   NULL,             -- created_at + sla_hours
    acted_by         BIGINT,
    acted_at         TIMESTAMP   NULL,
    escalated_to     BIGINT,
    created_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_step_level UNIQUE (requisition_id, approval_level),
    CONSTRAINT chk_step_status CHECK (status IN ('WAITING','PENDING','APPROVED','REJECTED','RETURNED','ESCALATED','SKIPPED')),
    CONSTRAINT fk_step_requisition FOREIGN KEY (requisition_id)   REFERENCES purchase_requisitions (id) ON DELETE CASCADE,
    CONSTRAINT fk_step_role        FOREIGN KEY (approver_role_id) REFERENCES roles (id),
    CONSTRAINT fk_step_assigned    FOREIGN KEY (assigned_to)      REFERENCES users (id),
    CONSTRAINT fk_step_acted_by    FOREIGN KEY (acted_by)         REFERENCES users (id),
    CONSTRAINT fk_step_escalated   FOREIGN KEY (escalated_to)     REFERENCES users (id)
);

-- ---------------------------------------------------------------------
-- D. PURCHASE ORDER MANAGEMENT (Module 3)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS purchase_orders (
    id                     BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    po_number              VARCHAR(30)   NOT NULL UNIQUE,   -- e.g. PO-2026-00001
    requisition_id         BIGINT        NOT NULL,          -- every PO comes from an approved PR
    supplier_id            BIGINT        NOT NULL,
    created_by             BIGINT        NOT NULL,          -- procurement officer (or final approver for automatic POs)
    order_date             DATE          NOT NULL,
    expected_delivery_date DATE,
    sub_total              DECIMAL(15,2) NOT NULL DEFAULT 0,
    tax_amount             DECIMAL(15,2) NOT NULL DEFAULT 0,
    grand_total            DECIMAL(15,2) NOT NULL DEFAULT 0,
    currency               CHAR(3)       NOT NULL DEFAULT 'INR',
    payment_terms          VARCHAR(50),
    delivery_address       VARCHAR(255),
    status                 VARCHAR(30)   NOT NULL DEFAULT 'CREATED',
    supplier_confirmed_at  TIMESTAMP     NULL,
    delivered_at           TIMESTAMP     NULL,
    auto_generated         BOOLEAN       NOT NULL DEFAULT FALSE,  -- created by the system on approval (M4)
    selection_score        DECIMAL(5,2),                          -- winner's score out of 100
    selection_note         VARCHAR(500),                          -- why this supplier was chosen
    dispatched_at          TIMESTAMP     NULL,
    tracking_reference     VARCHAR(100),                          -- courier / docket number
    created_at             TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at             TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_po_status CHECK (status IN ('CREATED','SENT','CONFIRMED','PROCESSING',
        'DISPATCHED','PARTIALLY_DELIVERED','DELIVERED','CLOSED','CANCELLED')),
    CONSTRAINT fk_po_requisition FOREIGN KEY (requisition_id) REFERENCES purchase_requisitions (id),
    CONSTRAINT fk_po_supplier    FOREIGN KEY (supplier_id)    REFERENCES suppliers (id),
    CONSTRAINT fk_po_created_by  FOREIGN KEY (created_by)     REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS po_items (
    id                  BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    po_id               BIGINT        NOT NULL,
    requisition_item_id BIGINT,
    item_name           VARCHAR(150)  NOT NULL,
    quantity            DECIMAL(12,2) NOT NULL,
    unit                VARCHAR(20)   NOT NULL DEFAULT 'NOS',
    unit_price          DECIMAL(15,2) NOT NULL,
    tax_percent         DECIMAL(5,2)  NOT NULL DEFAULT 18.00,   -- GST
    line_total          DECIMAL(15,2) NOT NULL,
    received_quantity   DECIMAL(12,2) NOT NULL DEFAULT 0,       -- drives PARTIALLY_DELIVERED / DELIVERED
    CONSTRAINT chk_poi_quantity CHECK (quantity > 0 AND received_quantity >= 0),
    CONSTRAINT fk_poi_po       FOREIGN KEY (po_id)               REFERENCES purchase_orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_poi_req_item FOREIGN KEY (requisition_item_id) REFERENCES requisition_items (id)
);

-- Timeline of every PO status change -> real-time tracking + delivery-time analytics
CREATE TABLE IF NOT EXISTS po_status_history (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    po_id       BIGINT       NOT NULL,
    from_status VARCHAR(30),
    to_status   VARCHAR(30)  NOT NULL,
    changed_by  BIGINT,
    remarks     VARCHAR(500),
    changed_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_posh_po   FOREIGN KEY (po_id)      REFERENCES purchase_orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_posh_user FOREIGN KEY (changed_by) REFERENCES users (id)
);

-- Supplier scorecard, one evaluation per completed PO (Module 1 performance tracking)
CREATE TABLE IF NOT EXISTS supplier_performance (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    supplier_id     BIGINT       NOT NULL,
    po_id           BIGINT       NOT NULL UNIQUE,
    on_time_score   TINYINT      NOT NULL,         -- 1..5
    quality_score   TINYINT      NOT NULL,         -- 1..5
    price_score     TINYINT      NOT NULL,         -- 1..5
    overall_score   DECIMAL(3,2) NOT NULL,         -- average of the three
    remarks         VARCHAR(500),
    evaluated_by    BIGINT       NOT NULL,
    evaluated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sp_scores CHECK (on_time_score BETWEEN 1 AND 5
                                AND quality_score BETWEEN 1 AND 5
                                AND price_score   BETWEEN 1 AND 5),
    CONSTRAINT fk_sp_supplier FOREIGN KEY (supplier_id)  REFERENCES suppliers (id),
    CONSTRAINT fk_sp_po       FOREIGN KEY (po_id)        REFERENCES purchase_orders (id),
    CONSTRAINT fk_sp_user     FOREIGN KEY (evaluated_by) REFERENCES users (id)
);

-- ---------------------------------------------------------------------
-- E. AUDIT & NOTIFICATIONS (Module 5 + workflow alerts)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS audit_logs (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    entity_type  VARCHAR(50)  NOT NULL,            -- SUPPLIER, REQUISITION, PURCHASE_ORDER, USER ...
    entity_id    BIGINT       NOT NULL,
    action       VARCHAR(30)  NOT NULL,            -- CREATE, UPDATE, DELETE, APPROVE, REJECT, LOGIN ...
    performed_by BIGINT,
    old_value    TEXT,                             -- JSON snapshot before change
    new_value    TEXT,                             -- JSON snapshot after change
    ip_address   VARCHAR(45),
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_user FOREIGN KEY (performed_by) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS notifications (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT       NOT NULL,
    type           VARCHAR(40)  NOT NULL,          -- APPROVAL_PENDING, PR_APPROVED, PR_REJECTED, PO_DELAYED, ESCALATION ...
    title          VARCHAR(150) NOT NULL,
    message        VARCHAR(500) NOT NULL,
    reference_type VARCHAR(30),                    -- REQUISITION / PURCHASE_ORDER
    reference_id   BIGINT,
    is_read        BOOLEAN      NOT NULL DEFAULT FALSE,
    email_sent     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- ---------------------------------------------------------------------
-- F. PURCHASE REQUEST MODULE (weekend assignment - simplified module)
--    Mapped by entity/PurchaseRequest.java
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS purchase_requests (
    request_id      BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    requester_name  VARCHAR(100)  NOT NULL,
    department      VARCHAR(50)   NOT NULL,
    item_name       VARCHAR(150)  NOT NULL,
    category        VARCHAR(100)  NOT NULL,
    quantity        INT           NOT NULL,
    estimated_price DECIMAL(15,2) NOT NULL,           -- estimated price per item
    justification   VARCHAR(500)  NOT NULL,
    status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_preq_quantity CHECK (quantity > 0),
    CONSTRAINT chk_preq_price    CHECK (estimated_price > 0),
    CONSTRAINT chk_preq_status   CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED'))
);

-- ---------------------------------------------------------------------
-- G. MILESTONE 5: supplier exit, complaints, invoices and payments
--    INACTIVE supplier status = partnership ended (approved exit request)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS supplier_exit_requests (
    id                BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    supplier_id       BIGINT       NOT NULL,
    requested_by      BIGINT       NOT NULL,           -- supplier portal user
    reason            VARCHAR(500) NOT NULL,
    last_working_date DATE         NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    decided_by        BIGINT,
    decided_at        TIMESTAMP    NULL,
    decision_note     VARCHAR(500),
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_exit_status CHECK (status IN ('PENDING','APPROVED','REJECTED','WITHDRAWN')),
    CONSTRAINT fk_exit_supplier   FOREIGN KEY (supplier_id)  REFERENCES suppliers (id),
    CONSTRAINT fk_exit_requested  FOREIGN KEY (requested_by) REFERENCES users (id),
    CONSTRAINT fk_exit_decided    FOREIGN KEY (decided_by)   REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS complaints (
    id               BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    complaint_number VARCHAR(30)   NOT NULL UNIQUE,     -- e.g. CMP-2026-00001
    raised_by        BIGINT        NOT NULL,
    from_supplier    BOOLEAN       NOT NULL DEFAULT FALSE,
    category         VARCHAR(30)   NOT NULL,
    handler_role     VARCHAR(50)   NOT NULL,            -- team that resolves it
    po_id            BIGINT,
    supplier_id      BIGINT,
    subject          VARCHAR(150)  NOT NULL,
    description      VARCHAR(1000) NOT NULL,
    status           VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
    resolution       VARCHAR(1000),
    resolved_by      BIGINT,
    resolved_at      TIMESTAMP     NULL,
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_complaint_category CHECK (category IN ('DELIVERY','QUALITY','PAYMENT','SUPPLIER_CONDUCT','PORTAL_ISSUE','OTHER')),
    CONSTRAINT chk_complaint_status   CHECK (status IN ('OPEN','IN_PROGRESS','RESOLVED','CLOSED')),
    CONSTRAINT fk_complaint_raised   FOREIGN KEY (raised_by)   REFERENCES users (id),
    CONSTRAINT fk_complaint_po       FOREIGN KEY (po_id)       REFERENCES purchase_orders (id),
    CONSTRAINT fk_complaint_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (id),
    CONSTRAINT fk_complaint_resolved FOREIGN KEY (resolved_by) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS invoices (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    invoice_number    VARCHAR(50)   NOT NULL,           -- the supplier's own invoice number
    po_id             BIGINT        NOT NULL,
    supplier_id       BIGINT        NOT NULL,
    submitted_by      BIGINT        NOT NULL,
    invoice_date      DATE          NOT NULL,
    amount            DECIMAL(15,2) NOT NULL,           -- including GST
    due_date          DATE          NOT NULL,           -- invoice date + payment terms (NET_30 = 30 days)
    status            VARCHAR(20)   NOT NULL DEFAULT 'SUBMITTED',
    reviewed_by       BIGINT,
    reviewed_at       TIMESTAMP     NULL,
    review_note       VARCHAR(500),
    payment_method    VARCHAR(20),
    payment_reference VARCHAR(100),
    paid_on           DATE,
    paid_by           BIGINT,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_invoice_supplier_number UNIQUE (supplier_id, invoice_number),
    CONSTRAINT chk_invoice_amount  CHECK (amount > 0),
    CONSTRAINT chk_invoice_status  CHECK (status IN ('SUBMITTED','APPROVED','REJECTED','PAID')),
    CONSTRAINT chk_invoice_method  CHECK (payment_method IS NULL OR payment_method IN ('NEFT','RTGS','IMPS','CHEQUE')),
    CONSTRAINT fk_invoice_po        FOREIGN KEY (po_id)        REFERENCES purchase_orders (id),
    CONSTRAINT fk_invoice_supplier  FOREIGN KEY (supplier_id)  REFERENCES suppliers (id),
    CONSTRAINT fk_invoice_submitted FOREIGN KEY (submitted_by) REFERENCES users (id),
    CONSTRAINT fk_invoice_reviewed  FOREIGN KEY (reviewed_by)  REFERENCES users (id),
    CONSTRAINT fk_invoice_paid      FOREIGN KEY (paid_by)      REFERENCES users (id)
);

-- ---------------------------------------------------------------------
-- H. ADMIN SETTINGS AND APPROVAL DELEGATION
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS app_settings (
    setting_key   VARCHAR(60)  NOT NULL PRIMARY KEY,   -- e.g. SELECTION_WEIGHT_PRICE
    setting_value VARCHAR(200) NOT NULL,
    updated_by    BIGINT,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_settings_user FOREIGN KEY (updated_by) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS approval_delegations (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    from_user_id BIGINT       NOT NULL,             -- approver who is away
    to_user_id   BIGINT       NOT NULL,             -- colleague who approves meanwhile
    start_date   DATE         NOT NULL,
    end_date     DATE         NOT NULL,
    reason       VARCHAR(200),
    active       BOOLEAN      NOT NULL DEFAULT TRUE, -- FALSE once cancelled
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_delegation_dates CHECK (end_date >= start_date),
    CONSTRAINT chk_delegation_users CHECK (from_user_id <> to_user_id),
    CONSTRAINT fk_delegation_from FOREIGN KEY (from_user_id) REFERENCES users (id),
    CONSTRAINT fk_delegation_to   FOREIGN KEY (to_user_id)   REFERENCES users (id)
);

-- ---------------------------------------------------------------------
-- I. PURCHASE ORDER CHAT (procurement team ↔ supplier)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS po_messages (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    po_id             BIGINT        NOT NULL,
    sender_id         BIGINT        NOT NULL,
    from_supplier     BOOLEAN       NOT NULL,
    body              VARCHAR(1000) NOT NULL,
    read_by_company   BOOLEAN       NOT NULL DEFAULT FALSE,
    read_by_supplier  BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_po_message_po     FOREIGN KEY (po_id)     REFERENCES purchase_orders (id),
    CONSTRAINT fk_po_message_sender FOREIGN KEY (sender_id) REFERENCES users (id)
);

-- ---------------------------------------------------------------------
-- J. INSPECTION AND RETURNS (goods rejected after delivery)
-- REQUESTED → ACCEPTED (supplier: replacement or credit note) or DISPUTED → CLOSED (procurement)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS goods_returns (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    return_number     VARCHAR(30)   NOT NULL,
    po_id             BIGINT        NOT NULL,
    po_item_id        BIGINT        NOT NULL,
    quantity          DECIMAL(12,2) NOT NULL,
    reason            VARCHAR(30)   NOT NULL,
    details           VARCHAR(500),
    status            VARCHAR(20)   NOT NULL DEFAULT 'REQUESTED',
    resolution        VARCHAR(20),
    supplier_note     VARCHAR(500),
    closing_note      VARCHAR(500),
    raised_by         BIGINT        NOT NULL,
    closed_by         BIGINT,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at      TIMESTAMP     NULL,
    closed_at         TIMESTAMP     NULL,
    CONSTRAINT uq_return_number      UNIQUE (return_number),
    CONSTRAINT chk_return_quantity   CHECK (quantity > 0),
    CONSTRAINT chk_return_reason     CHECK (reason IN ('DAMAGED','WRONG_ITEM','QUALITY_ISSUE','EXPIRED','OTHER')),
    CONSTRAINT chk_return_status     CHECK (status IN ('REQUESTED','ACCEPTED','DISPUTED','CLOSED')),
    CONSTRAINT chk_return_resolution CHECK (resolution IS NULL OR resolution IN ('REPLACEMENT','CREDIT_NOTE')),
    CONSTRAINT fk_return_po          FOREIGN KEY (po_id)      REFERENCES purchase_orders (id),
    CONSTRAINT fk_return_item        FOREIGN KEY (po_item_id) REFERENCES po_items (id),
    CONSTRAINT fk_return_raised      FOREIGN KEY (raised_by)  REFERENCES users (id),
    CONSTRAINT fk_return_closed      FOREIGN KEY (closed_by)  REFERENCES users (id)
);

-- ---------------------------------------------------------------------
-- K. REQUEST FOR QUOTATION (RFQ): Procurement asks several suppliers for prices,
--    each supplier quotes (sealed: suppliers never see each other's prices), the best quote becomes the PO
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS rfqs (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rfq_number        VARCHAR(30)   NOT NULL,
    requisition_id    BIGINT        NOT NULL,
    note              VARCHAR(500),
    due_date          DATE          NOT NULL,
    status            VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
    created_by        BIGINT        NOT NULL,
    po_id             BIGINT,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    awarded_at        TIMESTAMP     NULL,
    CONSTRAINT uq_rfq_number   UNIQUE (rfq_number),
    CONSTRAINT chk_rfq_status  CHECK (status IN ('OPEN','AWARDED','CANCELLED')),
    CONSTRAINT fk_rfq_pr       FOREIGN KEY (requisition_id) REFERENCES purchase_requisitions (id),
    CONSTRAINT fk_rfq_creator  FOREIGN KEY (created_by)     REFERENCES users (id),
    CONSTRAINT fk_rfq_po       FOREIGN KEY (po_id)          REFERENCES purchase_orders (id)
);

CREATE TABLE IF NOT EXISTS rfq_quotes (
    id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    rfq_id            BIGINT        NOT NULL,
    supplier_id       BIGINT        NOT NULL,
    status            VARCHAR(20)   NOT NULL DEFAULT 'INVITED',
    delivery_days     INT,
    note              VARCHAR(500),
    total_amount      DECIMAL(15,2),                    -- including 18% GST
    submitted_at      TIMESTAMP     NULL,
    CONSTRAINT uq_rfq_supplier    UNIQUE (rfq_id, supplier_id),
    CONSTRAINT chk_quote_status   CHECK (status IN ('INVITED','SUBMITTED','DECLINED','AWARDED','LOST')),
    CONSTRAINT chk_quote_days     CHECK (delivery_days IS NULL OR delivery_days BETWEEN 1 AND 365),
    CONSTRAINT fk_quote_rfq       FOREIGN KEY (rfq_id)      REFERENCES rfqs (id),
    CONSTRAINT fk_quote_supplier  FOREIGN KEY (supplier_id) REFERENCES suppliers (id)
);

CREATE TABLE IF NOT EXISTS rfq_quote_lines (
    id                  BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    quote_id            BIGINT        NOT NULL,
    requisition_item_id BIGINT        NOT NULL,
    unit_price          DECIMAL(15,2) NOT NULL,
    CONSTRAINT uq_quote_line      UNIQUE (quote_id, requisition_item_id),
    CONSTRAINT chk_quote_price    CHECK (unit_price > 0),
    CONSTRAINT fk_line_quote      FOREIGN KEY (quote_id)            REFERENCES rfq_quotes (id),
    CONSTRAINT fk_line_item       FOREIGN KEY (requisition_item_id) REFERENCES requisition_items (id)
);
