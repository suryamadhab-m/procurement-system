# Role–Permission Matrix – Enterprise Procurement System

> [!NOTE]
> This is the Milestone 1 plan. For the roles as they work in the running system (including suppliers, complaints, invoices and supplier approval), see [`roles-and-permissions.md`](roles-and-permissions.md).

**Owner:** Amar (Role 5 – Security & integration design)

This document defines **who can do what** in the system. It is the basis for role-based access control (RBAC): every API in [`api-spec.md`](api-spec.md) is protected according to this matrix (see [`security-integration-plan.md`](security-integration-plan.md)).

---

## 1. Roles

| Role | Who | Main responsibility |
|---|---|---|
| **EMPLOYEE** | Any staff member | Raises purchase requisitions |
| **MANAGER** | Department head / reporting manager | Level 1 approval for their own team |
| **PROCUREMENT_OFFICER** | Procurement team | Level 2 review, supplier management, purchase orders |
| **FINANCE** | Finance team | Level 3 approval (≥ Rs 1,00,000 or low budget), budget control |
| **ADMIN** | System administrator | Users, roles, approval rules, master data |

A user can have **more than one role** (table `user_roles`). For example, a manager is also an employee and can raise requisitions.

---

## 2. Permission matrix

✓ = allowed · ✓* = allowed with a condition (see notes) · blank = not allowed

### 2.1 Requisitions (Module 2)

| Action | Employee | Manager | Procurement | Finance | Admin |
|---|:---:|:---:|:---:|:---:|:---:|
| Create a requisition | ✓ | ✓ | ✓ | ✓ | |
| Edit own requisition (DRAFT / RETURNED only) | ✓* | ✓* | ✓* | ✓* | |
| Submit / cancel own requisition | ✓* | ✓* | ✓* | ✓* | |
| View own requisitions | ✓ | ✓ | ✓ | ✓ | |
| View department requisitions | | ✓* | | | |
| View all requisitions | | | ✓ | ✓ | ✓ |

### 2.2 Approvals (Module 2)

| Action | Employee | Manager | Procurement | Finance | Admin |
|---|:---:|:---:|:---:|:---:|:---:|
| View my approval queue | | ✓ | ✓ | ✓ | |
| Approve / reject / return – Level 1 | | ✓* | | | |
| Approve / reject / return – Level 2 | | | ✓ | | |
| Approve / reject / return – Level 3 (≥ Rs 1,00,000) | | | | ✓ | |
| View approval history | ✓* | ✓ | ✓ | ✓ | ✓ |

### 2.3 Suppliers and categories (Module 1)

| Action | Employee | Manager | Procurement | Finance | Admin |
|---|:---:|:---:|:---:|:---:|:---:|
| View suppliers and categories | ✓ | ✓ | ✓ | ✓ | ✓ |
| Register / update a supplier | | | ✓ | | ✓ |
| Verify / suspend / blacklist a supplier | | | ✓ | | ✓ |
| Add / edit categories | | | | | ✓ |

### 2.4 Purchase orders (Module 3)

| Action | Employee | Manager | Procurement | Finance | Admin |
|---|:---:|:---:|:---:|:---:|:---:|
| Create a PO from an APPROVED requisition | | | ✓ | | |
| Update PO status (sent, confirmed, closed, cancelled) | | | ✓ | | |
| Record deliveries | | | ✓ | | |
| Rate supplier performance | | | ✓ | | |
| View POs | ✓* | | ✓ | ✓ | ✓ |

### 2.5 Reports (Module 4)

| Action | Employee | Manager | Procurement | Finance | Admin |
|---|:---:|:---:|:---:|:---:|:---:|
| Spend report | | ✓* | ✓ | ✓ | ✓ |
| Budget utilisation | | ✓* | ✓ | ✓ | ✓ |
| Supplier performance report | | | ✓ | ✓ | ✓ |
| Export reports (PDF / Excel) | | ✓* | ✓ | ✓ | ✓ |

### 2.6 Administration

| Action | Employee | Manager | Procurement | Finance | Admin |
|---|:---:|:---:|:---:|:---:|:---:|
| Manage users and assign roles | | | | | ✓ |
| Manage approval rules (levels, limits, SLA) | | | | | ✓ |
| Manage department budgets | | | | ✓ | ✓ |
| View audit logs | | | | | ✓ |

---

## 3. Conditions (✓*)

| # | Condition |
|---|---|
| 1 | **Own records only:** a user edits, submits or cancels only requisitions they created, and only in DRAFT or RETURNED (edit) / DRAFT or SUBMITTED (cancel) status. |
| 2 | **Own department only:** a manager sees requisitions and reports for their own department only. |
| 3 | **Assigned approver only:** a manager approves Level 1 only when they are the requester's reporting manager (`users.manager_id`). |
| 4 | **No self-approval:** nobody can approve a requisition they raised, even if they hold the approver role. |
| 5 | **Employees** can view the approval history and the PO linked to their own requisitions only. |

---

## 4. How the matrix is enforced

1. **Role check (endpoint level):** Spring Security checks the role from the JWT before the request reaches the controller, e.g. `@PreAuthorize("hasRole('FINANCE')")`.
2. **Ownership / department check (data level):** the service layer checks conditions 1–5 against the database (requester, department, assigned approver).
3. **Result:** not logged in → **401**; logged in but not allowed → **403**.

Details are in [`security-integration-plan.md`](security-integration-plan.md).
