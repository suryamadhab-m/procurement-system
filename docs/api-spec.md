# API Specification – Enterprise Procurement System

**Owner:** Vedant (Role 4 – API design)

This document lists the REST APIs the system will expose, the rules every API follows, and full request/response examples for four key endpoints. The machine-readable version of those four endpoints is in [`openapi.yaml`](openapi.yaml).

Roles allowed come from Amar's role–permission matrix (`role-permission-matrix.md`). Status values come from Tejas's workflow design (`workflow-design.md`).

---

## 1. Conventions

| Rule | Value |
|---|---|
| Base URL | `http://localhost:8080` (local) · all APIs start with **`/api`** |
| Format | JSON in and out (`Content-Type: application/json`) |
| Naming | Plural nouns for resources (`/api/suppliers`, `/api/requisitions`); actions as sub-paths (`/submit`, `/approve`) |
| Authentication | `Authorization: Bearer <JWT>` on every request except login |
| Acting user (Milestones 2–3) | Until JWT login is built in Milestone 4, write requests send **`X-User-Id: <user id>`** to say who is acting. Missing header → **400**. Sample users: Rahul = 6 (employee), Anita = 1 (IT manager), Vikram = 3 (procurement), Neha = 4 (finance), Admin = 5 |
| Paging | Lists accept `?page=0&size=20`; the response includes `totalElements` and `totalPages` |
| Dates | ISO-8601, e.g. `2026-11-17T10:30:00` |
| Money | Decimal numbers with 2 places, currency INR |

### Status codes

| Code | Meaning | Example |
|---|---|---|
| 200 OK | Request succeeded | Get a requisition |
| 201 Created | New resource created | Create a requisition |
| 400 Bad Request | Invalid input | Quantity is 0 |
| 401 Unauthorized | Not logged in or token expired | Missing token |
| 403 Forbidden | Logged in but role not allowed | Employee tries to approve |
| 404 Not Found | ID does not exist | Requisition 999 |
| 409 Conflict | Action not allowed in the current state | Editing an APPROVED requisition |

### Error format
Every error uses the same structure (produced by `GlobalExceptionHandler`):

```json
{
  "timestamp": "2026-11-17T10:30:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "details": {
    "items[0].quantity": "Quantity must be greater than zero"
  }
}
```

---

## 2. Endpoint list

Role abbreviations: **Emp** = Employee · **Mgr** = Manager · **Proc** = Procurement Officer · **Fin** = Finance · **Admin**. "All" means any logged-in user.

### 2.1 Authentication

| Method | URL | Purpose | Roles allowed |
|---|---|---|---|
| POST | `/api/auth/login` | Log in with email + password, returns a JWT | Public |
| GET | `/api/users/me` | Details and roles of the logged-in user | All |

### 2.2 Suppliers and categories (Module 1)

| Method | URL | Purpose | Roles allowed |
|---|---|---|---|
| GET | `/api/suppliers?status=` | List suppliers (filter by status) | All |
| POST | `/api/suppliers` | Register a supplier (status PENDING_VERIFICATION) | Proc, Admin |
| GET | `/api/suppliers/{id}` | Supplier details | All |
| PUT | `/api/suppliers/{id}` | Update supplier details | Proc, Admin |
| PATCH | `/api/suppliers/{id}/status` | Verify, suspend or blacklist | Proc, Admin |
| GET | `/api/categories` | List procurement categories | All |
| POST | `/api/categories` | Add a category | Admin |

### 2.3 Requisitions (Module 2)

| Method | URL | Purpose | Roles allowed |
|---|---|---|---|
| POST | `/api/requisitions` | Create a requisition (status DRAFT) | Emp, Mgr, Proc, Fin |
| GET | `/api/requisitions?status=` | List requisitions (employees see only their own) | All |
| GET | `/api/requisitions/{id}` | Requisition with items | Requester, approvers, Proc, Fin, Admin |
| PUT | `/api/requisitions/{id}` | Edit (only DRAFT or RETURNED) | Requester |
| POST | `/api/requisitions/{id}/submit` | Submit for approval → PENDING_MANAGER | Requester |
| POST | `/api/requisitions/{id}/cancel` | Cancel (only DRAFT or SUBMITTED) | Requester |

### 2.4 Approvals (Module 2)

| Method | URL | Purpose | Roles allowed |
|---|---|---|---|
| GET | `/api/approvals/pending` | My approval queue | Mgr, Proc, Fin |
| POST | `/api/approvals/{stepId}/approve` | Approve this level | Approver of that level (L1 Mgr, L2 Proc, L3 Fin) |
| POST | `/api/approvals/{stepId}/reject` | Reject (comment required) | Approver of that level |
| POST | `/api/approvals/{stepId}/return` | Return for changes (comment required) | Approver of that level |
| GET | `/api/requisitions/{id}/approval-history` | All approval steps and decisions | Requester, approvers, Admin |

### 2.5 Purchase orders (Module 3)

| Method | URL | Purpose | Roles allowed |
|---|---|---|---|
| POST | `/api/purchase-orders` | Create a PO from an APPROVED requisition | Proc |
| GET | `/api/purchase-orders?status=` | List POs | Proc, Fin, Admin |
| GET | `/api/purchase-orders/{id}` | PO with items | Proc, Fin, Admin, requester |
| PATCH | `/api/purchase-orders/{id}/status` | Change status (SENT, CONFIRMED, CLOSED, CANCELLED) | Proc |
| POST | `/api/purchase-orders/{id}/receipts` | Record delivered quantities | Proc |
| GET | `/api/purchase-orders/{id}/timeline` | Status history | Proc, Fin, Admin, requester |

### 2.6 Reports (Module 4)

| Method | URL | Purpose | Roles allowed |
|---|---|---|---|
| GET | `/api/reports/spend?groupBy=&from=&to=` | Spend by department / category / supplier | Mgr, Proc, Fin, Admin |
| GET | `/api/reports/supplier-performance` | Supplier scorecards | Proc, Fin, Admin |
| GET | `/api/reports/budget-utilization` | Budget used vs allocated per department | Mgr, Proc, Fin, Admin |
| GET | `/api/reports/{type}/export?format=pdf\|xlsx` | Download a report (inherits the report's roles) | See report above |

### 2.7 Administration

| Method | URL | Purpose | Roles allowed |
|---|---|---|---|
| GET / POST / PUT | `/api/admin/users` | Manage users and their roles | Admin |
| GET / POST / PUT | `/api/admin/approval-rules` | Manage approval levels and limits | Admin |

---

## 3. Key endpoints in detail

### 3.1 Create a requisition — `POST /api/requisitions`
**Roles:** Emp, Mgr, Proc, Fin · **Success:** 201 Created

Request:
```json
{
  "title": "Laptops for new project team",
  "justification": "Required for new project team members.",
  "categoryId": 1,
  "priority": "HIGH",
  "neededBy": "2026-12-15",
  "items": [
    {
      "itemName": "Laptop",
      "specification": "16 GB RAM, 512 GB SSD",
      "quantity": 5,
      "unit": "NOS",
      "estimatedUnitPrice": 50000.00,
      "preferredSupplierId": null
    }
  ]
}
```

Response `201 Created`:
```json
{
  "id": 1,
  "prNumber": "PR-2026-00001",
  "title": "Laptops for new project team",
  "requester": { "id": 7, "fullName": "Rahul" },
  "department": "IT",
  "category": "IT Hardware",
  "priority": "HIGH",
  "status": "DRAFT",
  "totalAmount": 250000.00,
  "currency": "INR",
  "neededBy": "2026-12-15",
  "items": [
    { "id": 1, "itemName": "Laptop", "quantity": 5, "unit": "NOS", "estimatedUnitPrice": 50000.00, "lineTotal": 250000.00 }
  ],
  "createdAt": "2026-11-17T10:30:00"
}
```

Validation: title, justification and at least one item are required; quantity > 0; price > 0; `neededBy` cannot be in the past. Errors return **400**.

---

### 3.2 Approve a step — `POST /api/approvals/{stepId}/approve`
**Roles:** the approver of that level · **Success:** 200 OK

Request:
```json
{ "comments": "Approved. Within department budget." }
```

Response `200 OK`:
```json
{
  "stepId": 11,
  "requisitionId": 1,
  "approvalLevel": 1,
  "stepStatus": "APPROVED",
  "actedBy": "Priya (Manager)",
  "actedAt": "2026-11-17T12:05:00",
  "requisitionStatus": "PENDING_PROCUREMENT",
  "nextApprovalLevel": 2
}
```

Errors: **403** if the user is not the approver of this level · **404** if the step does not exist · **409** if the step is not PENDING (e.g. already decided).

---

### 3.3 Create a purchase order — `POST /api/purchase-orders`
**Roles:** Proc · **Success:** 201 Created

Request:
```json
{
  "requisitionId": 1,
  "supplierId": 3,
  "expectedDeliveryDate": "2026-12-10",
  "paymentTerms": "NET_30",
  "deliveryAddress": "IT Department, Bhubaneswar Office",
  "items": [
    { "requisitionItemId": 1, "quantity": 5, "unitPrice": 48500.00, "taxPercent": 18.00 }
  ]
}
```

Response `201 Created`:
```json
{
  "id": 1,
  "poNumber": "PO-2026-00001",
  "requisitionId": 1,
  "supplier": { "id": 3, "legalName": "TechSource Pvt Ltd" },
  "status": "CREATED",
  "orderDate": "2026-11-18",
  "expectedDeliveryDate": "2026-12-10",
  "subTotal": 242500.00,
  "taxAmount": 43650.00,
  "grandTotal": 286150.00,
  "currency": "INR"
}
```

Errors: **409** if the requisition is not APPROVED · **400** if the supplier is not ACTIVE · **404** if the requisition or supplier does not exist.

---

### 3.4 Spend report — `GET /api/reports/spend?groupBy=department&from=2026-04-01&to=2027-03-31`
**Roles:** Mgr, Proc, Fin, Admin · **Success:** 200 OK

Response:
```json
{
  "groupBy": "department",
  "from": "2026-04-01",
  "to": "2027-03-31",
  "currency": "INR",
  "totalSpend": 1286150.00,
  "rows": [
    { "key": "IT", "poCount": 4, "totalSpend": 986150.00, "budgetAllocated": 5000000.00, "budgetUsedPercent": 19.72 },
    { "key": "HR", "poCount": 2, "totalSpend": 300000.00, "budgetAllocated": 1000000.00, "budgetUsedPercent": 30.00 }
  ]
}
```

`groupBy` accepts `department`, `category` or `supplier`. An invalid value or a `from` date after `to` returns **400**.

### 3.5 Reporting endpoints — Milestone 3

All reporting endpoints require `X-User-Id`. Managers can see only their own department's spend and budget rows. Supplier performance is restricted to Procurement, Finance and Admin, matching the role-permission matrix.

- `GET /api/reports/spend?groupBy=department&from=2026-04-01&to=2027-03-31` groups non-cancelled purchase orders by their order date. The date bounds are inclusive. Spend rows grouped by category or supplier have `budgetAllocated` and `budgetUsedPercent` set to `null`, because budgets are assigned to departments.
- `GET /api/reports/supplier-performance` returns average on-time, quality, price and overall scores for suppliers with evaluations.
- `GET /api/reports/budget-utilization` reports the current Indian fiscal year. `utilizedAmount` is committed plus consumed, and `availableAmount` is allocated minus committed minus consumed.
- `GET /api/reports/{type}/export?format=pdf|xlsx` supports `spend`, `supplier-performance` and `budget-utilization`. Spend exports also require `groupBy`, `from` and `to`. Exports are returned as downloadable attachments.

The report type endpoints return the standard `ApiResponse` JSON envelope. Invalid grouping, date ranges, report types or export formats return **400**.

---

## 4. Milestone 2 – implementation status

Endpoints from section 2 that are now built and running (Swagger UI: `http://localhost:8080/swagger-ui.html`).

| Area | Endpoint | Status |
|---|---|---|
| Approvals | `GET /api/approvals/pending` | ✅ Implemented |
| Approvals | `POST /api/approvals/{stepId}/approve` | ✅ Implemented |
| Approvals | `POST /api/approvals/{stepId}/reject` | ✅ Implemented |
| Approvals | `POST /api/approvals/{stepId}/return` | ✅ Implemented |
| Approvals | `GET /api/requisitions/{id}/approval-history` | ✅ Implemented |
| Users | `GET /api/users`, `GET /api/users/{id}` | ✅ Implemented |
| Users (admin) | `POST /api/admin/users`, `PUT /api/admin/users/{id}/roles` | ✅ Implemented |
| Audit | `GET /api/audit-logs?entityType=&entityId=` | ✅ Implemented |
| Notifications | `GET /api/notifications`, `PATCH /api/notifications/{id}/read` | ✅ Implemented |
| Suppliers / categories | section 2.2 | 🔄 In review (Shahiti) |
| Requisitions | section 2.3 | 🔄 In progress (Tejas) |
| Authentication | section 2.1 (JWT login) | Planned – Milestone 4 |

### 4.1 Approval queue — actual response

`GET /api/approvals/pending` with header `X-User-Id: 1` (Anita, IT manager):

```json
{
  "success": true,
  "message": "1 pending approval(s)",
  "data": [
    {
      "stepId": 1,
      "requisitionId": 1,
      "prNumber": "PR-2026-00001",
      "title": "Laptops for new joiners",
      "requesterName": "Rahul Sharma",
      "department": "Information Technology",
      "totalAmount": 250000.00,
      "priority": "MEDIUM",
      "approvalLevel": 1,
      "approverRole": "MANAGER",
      "dueAt": "2026-12-02T10:30:00",
      "overdue": false
    }
  ],
  "timestamp": "2026-11-30T10:30:00"
}
```

The queue shows only PENDING steps where the user has the step's role, the step is assigned to them
(or to nobody), and the requisition is not their own.

### 4.2 Approve — actual response

`POST /api/approvals/1/approve` with header `X-User-Id: 1` and body `{ "comments": "Approved for the new team" }`:

```json
{
  "success": true,
  "message": "Level 1 approved. Requisition is now PENDING_PROCUREMENT",
  "data": {
    "stepId": 1,
    "requisitionId": 1,
    "prNumber": "PR-2026-00001",
    "approvalLevel": 1,
    "approverRole": "MANAGER",
    "status": "APPROVED",
    "assignedToName": "Anita Rao",
    "actedByName": "Anita Rao",
    "actedAt": "2026-11-30T10:31:00",
    "comments": "Approved for the new team",
    "dueAt": "2026-12-02T10:30:00",
    "overdue": false,
    "requisitionStatus": "PENDING_PROCUREMENT",
    "currentApprovalLevel": 2
  },
  "timestamp": "2026-11-30T10:31:00"
}
```

Comments are optional to approve; the body can be left out.

### 4.3 Errors (as implemented)

| Situation | Code | Message |
|---|---|---|
| `X-User-Id` header missing | 400 | X-User-Id header is required (the ID of the user doing this action). |
| Reject / return without comments | 400 | Comments are required to reject a requisition. |
| Approving your own requisition | 403 | You cannot approve your own requisition. |
| Wrong role for this level | 403 | Level 2 needs the PROCUREMENT_OFFICER role. |
| Another manager than the assigned one | 403 | This step is assigned to Anita Rao. |
| Unknown step / requisition / user | 404 | Approval step with ID 99 does not exist |
| Step already decided | 409 | Approval step 1 is APPROVED. Only PENDING steps can be approved, rejected or returned. |

Tested by `ApprovalControllerTest` (5 HTTP-level tests) and `ApprovalEngineServiceTest` (8 rule tests).