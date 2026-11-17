# Workflow Architecture Documentation – Milestone 1

**Project:** Development of Enterprise Procurement System
**Program:** Infosys Springboard Internship × Vidzai Digital
**Milestone:** 1 – Environment Setup & Procurement Design (Weeks 1–2)
**Repository:** https://github.com/suryamadhab-m/procurement-system

| Member | Role | Section |
|---|---|---|
| Surya | Role 1 – Repo lead, integration & architecture | 1, 2, 7, 8 |
| Shahiti | Role 2 – Database design | 3 |
| Tejas | Role 3 – Workflow design | 4 |
| Vedant | Role 4 – API design | 5 |
| Amar | Role 5 – Security & integration design | 6 |

> **Status of this document:** sections marked **⏳ TODO** are filled in when that member's pull request is merged.

---

## 1. Introduction

Organisations often handle purchasing through emails, spreadsheets and manual approvals, which causes delays, errors, scattered supplier records and poor visibility of spending.

The **Enterprise Procurement System** centralises the whole purchasing process in one platform:
- employees raise purchase requisitions;
- requisitions go through a multi-level approval workflow (Manager → Procurement → Finance);
- approved requisitions become purchase orders sent to verified suppliers;
- every step is tracked for analytics, budget control and audit.

The system has five modules:

| # | Module | Purpose |
|---|---|---|
| 1 | Procurement Master Data | Suppliers, categories, departments, approval hierarchy |
| 2 | Workflow Automation Engine | Requisitions and multi-level approvals |
| 3 | Purchase Order Management | PO creation, supplier confirmation, delivery tracking |
| 4 | Analytics & Reporting | Spend, budget and supplier performance reports |
| 5 | Security, Integration & Deployment | Login, role-based access, audit logs, ERP/email integration |

Milestone 1 delivers the **development environment**, the **database schema** and this **workflow architecture documentation**.

---

## 2. System architecture
*Owner: Surya · Full document: [architecture.md](architecture.md)*

![Architecture diagram](architecture-diagram.png)

The system is a layered Spring Boot application:

| Layer | Technology | Responsibility |
|---|---|---|
| Frontend | React | Screens for requisitions, approvals, suppliers, POs, dashboards |
| Security | Spring Security, JWT | Token validation, role-based access, audit logging |
| API | Spring Web MVC, Swagger | REST controllers, input validation, uniform error handling |
| Service | Spring Boot services | Business logic for all five modules |
| Data Access | Spring Data JPA, Hibernate | Repositories and transactions |
| Database | MySQL 8.4 | `procurement_db`, 18 tables |

**Request flow:** Browser → JWT check → Controller → Service → Repository → MySQL → JSON response.

---

## 3. Database design
*Owner: Shahiti · Files: [er-diagram.png](er-diagram.png), [data-dictionary.md](data-dictionary.md)*

> ⏳ **TODO (Shahiti's PR):** add the ER diagram image and a short summary of the data dictionary.

The schema (`src/main/resources/schema.sql`) has **18 tables in 5 groups**:

| Group | Tables |
|---|---|
| Users & organisation | roles, departments, users, user_roles |
| Master data (Module 1) | categories, suppliers, supplier_categories |
| Workflow (Module 2) | approval_rules, budgets, purchase_requisitions, requisition_items, approval_steps |
| Purchase orders (Module 3) | purchase_orders, po_items, po_status_history, supplier_performance |
| Audit & alerts (Module 5) | audit_logs, notifications |

Key relationships: departments 1→N users · users 1→N purchase_requisitions · purchase_requisitions 1→N requisition_items, approval_steps, purchase_orders · purchase_orders 1→N po_items, po_status_history · suppliers N↔M categories.

<!-- Shahiti: paste the ER diagram here, e.g. ![ER diagram](er-diagram.png) -->

---

## 4. Workflow design
*Owner: Tejas · Full document: [workflow-design.md](workflow-design.md)*

> ⏳ **TODO (after Tejas's PR is merged):** check the summary below matches the final version.

**Requisition lifecycle:** DRAFT → SUBMITTED → PENDING_MANAGER → PENDING_PROCUREMENT → (PENDING_FINANCE if ≥ Rs 1,00,000) → APPROVED → CONVERTED_TO_PO. At any approval level the request can be REJECTED (final) or RETURNED (back to DRAFT for edits). The requester can CANCEL before approval.

![Requisition lifecycle](diagrams/requisition-state-diagram.png)

**Purchase order lifecycle:** CREATED → SENT → CONFIRMED → PARTIALLY_DELIVERED → DELIVERED → CLOSED, or CANCELLED before delivery.

![PO lifecycle](diagrams/po-state-diagram.png)

**Approval sequence:**

![Approval sequence](diagrams/approval-sequence-diagram.png)

**Routing rules:**

| Level | Approver | Applies when | Time limit | If overdue |
|---|---|---|---|---|
| L1 | Manager | All requests | 48 h | Escalate to Admin |
| L2 | Procurement Officer | All requests | 48 h | Escalate to procurement lead |
| L3 | Finance | Total ≥ Rs 1,00,000 | 72 h | Escalate to finance head |

If the department's remaining budget is lower than the request amount, Finance approval is required regardless of amount.

---

## 5. API design
*Owner: Vedant · Full documents: [api-spec.md](api-spec.md), [openapi.yaml](openapi.yaml)*

> ⏳ **TODO (after Vedant's PR is merged):** check the summary below matches the final version.

- All APIs are under `/api`, use JSON, and need a JWT token except login.
- Status codes: 200, 201, 400, 401, 403, 404, 409. Every error has the same JSON format.
- Endpoint groups: Authentication · Suppliers & categories · Requisitions · Approvals · Purchase orders · Reports · Administration.
- Four key endpoints are specified in full, with an OpenAPI 3 draft: create requisition, approve step, create purchase order, spend report.

---

## 6. Security & integration design
*Owner: Amar · Files: [role-permission-matrix.md](role-permission-matrix.md), [security-integration-plan.md](security-integration-plan.md)*

> ⏳ **TODO (Amar's PR):** add the role–permission matrix and a short summary of the login (RBAC + JWT), audit logging and integration plan.

---

## 7. Environment setup & status
*Owner: Surya*

| Item | Version / detail |
|---|---|
| Java | JDK 17 (Eclipse Temurin) |
| Framework | Spring Boot 3.5.6 |
| ORM | Spring Data JPA / Hibernate 6.6 |
| Database | MySQL 8.4 LTS + MySQL Workbench |
| Build | Maven |
| IDE | IntelliJ IDEA |
| API docs | Swagger UI (springdoc-openapi) at `/swagger-ui.html` |
| Version control | Git + GitHub (private repo, feature branches, pull requests) |

**Verified:**
- The application starts and connects to MySQL.
- `schema.sql` creates all **18 tables**; `data.sql` loads 5 roles, 5 departments, 5 categories, 3 approval rules and 5 department budgets.
- `GET /api/system/status` returns `"schemaReady": true` and `"tablesPresent": "18/18"`.
- Swagger UI and `GET /actuator/health` (`"status": "UP"`) work.
- The project has been set up and run on each team member's laptop. <!-- Surya: update when all screenshots are in -->

---

## 8. Milestone 1 deliverables

| Deliverable | Where | Status |
|---|---|---|
| Functional project environment | Repo + section 7 | ✅ |
| Procurement database schema | `schema.sql`, section 3 | ✅ schema · ⏳ ER diagram |
| Workflow architecture documentation | This document + `docs/` | ⏳ in progress |
| Architecture diagram | `architecture-diagram.png` | ✅ |

**Next (Milestone 2, Weeks 3–4):** implement the supplier master data module, the workflow engine and multi-level approval, and start Postman API testing.
