# 📘 API Specification – Enterprise Procurement System

> **Owner:** Vedant (Role 4 – API design)
> **Machine-readable spec (Milestone 3):** [`openapi-m3.yaml`](openapi-m3.yaml)
> **Swagger UI:** <http://localhost:8080/swagger-ui.html>

This document lists the REST APIs the system exposes, the rules every API follows, and full request/response examples for four key endpoints.

- 🔐 **Roles allowed** come from Amar's role–permission matrix → [`role-permission-matrix.md`](role-permission-matrix.md)
- 🔄 **Status values** come from Tejas's workflow design → [`workflow-design.md`](workflow-design.md)

---

## 📑 Table of Contents

1. [Conventions](#1--conventions)
2. [Endpoint list](#2--endpoint-list)
3. [Key endpoints in detail](#3--key-endpoints-in-detail)
4. [Milestone 2 – implementation status](#4--milestone-2--implementation-status)
5. [Milestone 3 – implementation status](#5--milestone-3--implementation-status)

---

## 1. 📐 Conventions

| Rule | Value |
|---|---|
| **Base URL** | `http://localhost:8080` (local) · all APIs start with `/api` |
| **Format** | JSON in and out (`Content-Type: application/json`) |
| **Naming** | Plural nouns for resources (`/api/suppliers`, `/api/requisitions`); actions as sub-paths (`/submit`, `/approve`) |
| **Authentication** | JWT login is planned for **Milestone 4**. The current development API identifies the acting user with `X-User-Id` on endpoints that require a user context. |
| **Acting user** (Milestones 2–3) | Until JWT login is built in Milestone 4, write requests send `X-User-Id: <user id>` to say who is acting. Missing header → `400`. |
| **Paging** | Pagination is endpoint-specific. Do **not** assume every list endpoint supports `page` and `size`; check the endpoint definition. |
| **Dates** | ISO-8601, e.g. `2026-11-17T10:30:00` |
| **Money** | Decimal numbers with 2 places, currency `INR` |

### 👤 Sample users

| User | ID | Role |
|---|:---:|---|
| Rahul | `6` | Employee |
| Anita | `1` | IT Manager |
| Vikram | `3` | Procurement |
| Neha | `4` | Finance |
| Admin | `5` | Admin |

### 🚦 Status codes

| Code | Meaning | Example |
|:---:|---|---|
| ✅ `200 OK` | Request succeeded | Get a requisition |
| ✅ `201 Created` | New resource created | Create a requisition |
| ❌ `400 Bad Request` | Invalid input | Quantity is 0 |
| 🔒 `401 Unauthorized` | Not logged in or token expired | Missing token |
| ⛔ `403 Forbidden` | Logged in but role not allowed | Employee tries to approve |
| 🔍 `404 Not Found` | ID does not exist | Requisition 999 |
| ⚠️ `409 Conflict` | Action not allowed in the current state | Editing an `APPROVED` requisition |

### 🧯 Error format

Errors handled by the current `GlobalExceptionHandler` use this structure:

```json
{
  "success": false,
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "details": {
    "items[0].quantity": "Quantity must be greater than zero"
  },
  "timestamp": "2026-12-09T10:30:00"
}
```

---

## 2. 🧭 Endpoint list

**Role abbreviations:** `Emp` = Employee · `Mgr` = Manager · `Proc` = Procurement Officer · `Fin` = Finance · `Admin`. *"All"* means any logged-in user.

### 2.1 🔑 Authentication

| Method | URL | Purpose | Roles allowed |
|:---:|---|---|---|
| `POST` | `/api/auth/login` | Log in with email + password, returns a JWT | Public |
| `GET` | `/api/users/me` | Details and roles of the logged-in user | All |

### 2.2 🏭 Suppliers and categories (Module 1)

| Method | URL | Purpose | Roles allowed |
|:---:|---|---|---|
| `GET` | `/api/suppliers?status=` | List suppliers (filter by status) | All |
| `POST` | `/api/suppliers` | Register a supplier (status `PENDING_VERIFICATION`) | Proc, Admin |
| `GET` | `/api/suppliers/{id}` | Supplier details | All |
| `PUT` | `/api/suppliers/{id}` | Update supplier details | Proc, Admin |
| `PATCH` | `/api/suppliers/{id}/status` | Verify, suspend or blacklist | Proc, Admin |
| `GET` | `/api/categories` | List procurement categories | All |
| `POST` | `/api/categories` | Add a category | Admin |

### 2.3 📝 Requisitions (Module 2)

| Method | URL | Purpose | Roles allowed |
|:---:|---|---|---|
| `POST` | `/api/requisitions` | Create a requisition (status `DRAFT`) | Emp, Mgr, Proc, Fin |
| `GET` | `/api/requisitions?status=` | List requisitions (employees see only their own) | All |
| `GET` | `/api/requisitions/{id}` | Requisition with items | Requester, approvers, Proc, Fin, Admin |
| `PUT` | `/api/requisitions/{id}` | Edit (only `DRAFT` or `RETURNED`) | Requester |
| `POST` | `/api/requisitions/{id}/submit` | Submit for approval → `PENDING_MANAGER` | Requester |
| `POST` | `/api/requisitions/{id}/cancel` | Cancel (only `DRAFT` or `SUBMITTED`) | Requester |

### 2.4 ✅ Approvals (Module 2)

| Method | URL | Purpose | Roles allowed |
|:---:|---|---|---|
| `GET` | `/api/approvals/pending` | My approval queue | Mgr, Proc, Fin |
| `POST` | `/api/approvals/{stepId}/approve` | Approve this level | Approver of that level (L1 Mgr, L2 Proc, L3 Fin) |
| `POST` | `/api/approvals/{stepId}/reject` | Reject (comment required) | Approver of that level |
| `POST` | `/api/approvals/{stepId}/return` | Return for changes (comment required) | Approver of that level |
| `GET` | `/api/requisitions/{id}/approval-history` | All approval steps and decisions | Requester, approvers, Admin |

### 2.5 📦 Purchase orders (Module 3)

| Method | URL | Purpose | Roles allowed |
|:---:|---|---|---|
| `POST` | `/api/purchase-orders` | Create a PO from an `APPROVED` requisition | Proc |
| `GET` | `/api/purchase-orders?status=` | List POs | Proc, Fin, Admin |
| `GET` | `/api/purchase-orders/{id}` | PO with items | Proc, Fin, Admin, requester |
| `PATCH` | `/api/purchase-orders/{id}/status` | Change status (`SENT`, `CONFIRMED`, `CLOSED`, `CANCELLED`) | Proc |
| `POST` | `/api/purchase-orders/{id}/receipts` | Record delivered quantities | Proc |
| `GET` | `/api/purchase-orders/{id}/timeline` | Status history | Proc, Fin, Admin, requester |

### 2.6 📊 Reports (Module 4)

| Method | URL | Purpose | Roles allowed |
|:---:|---|---|---|
| `GET` | `/api/reports/spend?groupBy=&from=&to=` | Spend by department / category / supplier | Mgr, Proc, Fin, Admin |
| `GET` | `/api/reports/supplier-performance` | Supplier scorecards | Mgr, Proc, Fin, Admin |
| `GET` | `/api/reports/budget-utilization` | Budget used vs allocated per department | Mgr, Proc, Fin, Admin |
| `GET` | `/api/reports/{type}/export?format=pdf\|xlsx` | Download a report | Mgr, Proc, Fin, Admin |
|---|---|---|---|
| GET | `/api/reports/spend?groupBy=&from=&to=` | Spend by department / category / supplier | Mgr, Proc, Fin, Admin |
| GET | `/api/reports/supplier-performance` | Supplier scorecards | Proc, Fin, Admin |
| GET | `/api/reports/budget-utilization` | Budget used vs allocated per department | Mgr, Proc, Fin, Admin |
| GET | `/api/reports/{type}/export?format=pdf\|xlsx` | Download a report (inherits the report's roles) | See report above |

### 2.7 🛠️ Administration

| Method | URL | Purpose | Roles allowed |
|:---:|---|---|---|
| `GET` / `POST` / `PUT` | `/api/admin/users` | Manage users and their roles | Admin |
| `GET` / `POST` / `PUT` | `/api/admin/approval-rules` | Manage approval levels and limits | Admin |

---

## 3. 🔬 Key endpoints in detail

### 3.1 Create a requisition — `POST /api/requisitions`

**Roles:** Emp, Mgr, Proc, Fin · **Success:** `201 Created`

**Request**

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

**Response `201 Created`**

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

> [!IMPORTANT]
> **Validation:** `title`, `justification` and at least one item are required; `quantity > 0`; `price > 0`; `neededBy` cannot be in the past. Errors return `400`.

---

### 3.2 Approve a step — `POST /api/approvals/{stepId}/approve`

**Roles:** the approver of that level · **Success:** `200 OK`

**Request**

```json
{ "comments": "Approved. Within department budget." }
```

**Response `200 OK`**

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

**Errors**

| Code | When |
|:---:|---|
| `403` | User is not the approver of this level |
| `404` | Step does not exist |
| `409` | Step is not `PENDING` (e.g. already decided) |

---

### 3.3 Create a purchase order — `POST /api/purchase-orders`

**Roles:** Proc · **Success:** `201 Created`

**Request**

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

**Response `201 Created`**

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

**Errors**

| Code | When |
|:---:|---|
| `409` | Requisition is not `APPROVED` |
| `400` | Supplier is not `ACTIVE` |
| `404` | Requisition or supplier does not exist |

---

### 3.4 Spend report — `GET /api/reports/spend`

```http
GET /api/reports/spend?groupBy=department&from=2026-04-01&to=2027-03-31
```

**Roles:** Mgr, Proc, Fin, Admin · **Success:** `200 OK`

**Response**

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

## 4. 🚧 Milestone 2 – implementation status

Endpoints from [section 2](#2--endpoint-list) that are now built and running (Swagger UI: <http://localhost:8080/swagger-ui.html>).

| Area | Endpoint | Status |
|---|---|:---:|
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
| Authentication | section 2.1 (JWT login) | 🗓️ Planned – Milestone 4 |

### 4.1 Approval queue — actual response

```http
GET /api/approvals/pending
X-User-Id: 1
```

*(Anita, IT manager)*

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

> [!NOTE]
> The queue shows only `PENDING` steps where the user has the step's role, the step is assigned to them (or to nobody), and the requisition is **not their own**.

### 4.2 Approve — actual response

```http
POST /api/approvals/1/approve
X-User-Id: 1
Content-Type: application/json

{ "comments": "Approved for the new team" }
```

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

> [!TIP]
> Comments are optional to approve; the body can be left out.

### 4.3 Errors (as implemented)

| Situation | Code | Message |
|---|:---:|---|
| `X-User-Id` header missing | `400` | `X-User-Id header is required (the ID of the user doing this action).` |
| Reject / return without comments | `400` | `Comments are required to reject a requisition.` |
| Approving your own requisition | `403` | `You cannot approve your own requisition.` |
| Wrong role for this level | `403` | `Level 2 needs the PROCUREMENT_OFFICER role.` |
| Another manager than the assigned one | `403` | `This step is assigned to Anita Rao.` |
| Unknown step / requisition / user | `404` | `Approval step with ID 99 does not exist` |
| Step already decided | `409` | `Approval step 1 is APPROVED. Only PENDING steps can be approved, rejected or returned.` |

🧪 **Tested by:** `ApprovalControllerTest` (5 HTTP-level tests) and `ApprovalEngineServiceTest` (8 rule tests).

---

## 5. 🚀 Milestone 3 – implementation status

This section records the Milestone 3 endpoints assigned to the **requisition, approval, notification and audit-log** workstream.

> [!IMPORTANT]
> Endpoint paths and HTTP methods below were checked against the controller source available during documentation review. The unread-notification count endpoint was also tested successfully using `X-User-Id: 2`, returning `data.count = 1`. Other endpoints should be retested against the latest merged application before being marked fully verified.

### 5.1 Current request identity and response conventions

For endpoints that require an acting user, send:

```http
X-User-Id: <numeric user id>
```

The current development implementation uses this header; JWT authentication remains planned for Milestone 4.

Successful controller responses use the `ApiResponse` wrapper:

```json
{
  "success": true,
  "message": "Request completed successfully",
  "data": {},
  "timestamp": "2026-12-09T10:30:00"
}
```

The `data` property contains the endpoint-specific result. For list endpoints it contains an array; for the unread-count endpoint it contains an object with a `count` property.

### 5.2 Requisitions

**Base path:** `/api/requisitions`

| Method | Endpoint | Description | Success |
|:---:|---|---|:---:|
| `POST` | `/api/requisitions` | Create a draft requisition | `201` |
| `GET` | `/api/requisitions?status={status}` | List requisitions visible to the current user; optional status filter | `200` |
| `GET` | `/api/requisitions/{id}` | Retrieve a requisition by ID | `200` |
| `PUT` | `/api/requisitions/{id}` | Update an eligible requisition | `200` |
| `POST` | `/api/requisitions/{id}/submit` | Submit a requisition for approval | `200` |
| `POST` | `/api/requisitions/{id}/cancel` | Cancel an eligible requisition | `200` |

- All six controller methods accept the `X-User-Id` request header.
- Create and update accept a validated `RequisitionRequest` JSON body.
- Submit and cancel do not require a request body.
- Create returns HTTP `201`; the others return HTTP `200` on success.
- Business-rule and permission outcomes are handled by the service layer and exception handler.

### 5.3 Approvals

**Base path:** `/api`

| Method | Endpoint | Description | Success |
|:---:|---|---|:---:|
| `GET` | `/api/approvals/pending` | Retrieve the current user's pending approval queue | `200` |
| `POST` | `/api/approvals/{stepId}/approve` | Approve a pending approval step | `200` |
| `POST` | `/api/approvals/{stepId}/reject` | Reject a pending approval step | `200` |
| `POST` | `/api/approvals/{stepId}/return` | Return a pending step for changes | `200` |
| `GET` | `/api/requisitions/{id}/approval-history` | Retrieve the approval steps and decisions for a requisition | `200` |

- The pending-queue and decision endpoints accept `X-User-Id`.
- The approval-history controller method in the reviewed source **does not** declare this header.
- Approve, reject and return accept an optional `DecisionRequest` body. Its `comments` field is optional for approval and required by the business rules for rejection and return.

**Example decision body**

```json
{
  "comments": "Approved after reviewing the request."
}
```

The approval service enforces the approval-level role and assignment rules. Documented error cases:

| Code | When |
|:---:|---|
| `400` | Missing required comments |
| `403` | User is not permitted to act |
| `404` | Unknown step |
| `409` | Step is no longer pending |

### 5.4 Notifications

**Base path:** `/api/notifications`

| Method | Endpoint | Description | Success |
|:---:|---|---|:---:|
| `GET` | `/api/notifications` | Retrieve the current user's notifications, newest first | `200` |
| `GET` | `/api/notifications/unread-count` | Retrieve the current user's unread notification count | `200` |
| `PATCH` | `/api/notifications/{id}/read` | Mark one of the current user's notifications as read | `200` |

All three endpoints require `X-User-Id`.

**Example request**

```http
GET /api/notifications/unread-count
X-User-Id: 2
```

**Example successful response**

```json
{
  "success": true,
  "message": "Unread count fetched",
  "data": {
    "count": 1
  },
  "timestamp": "2026-12-09T10:30:00"
}
```

✅ The unread-count endpoint was tested successfully during Milestone 3 integration. With `X-User-Id: 2`, the API returned `data.count` equal to `1`.

> [!NOTE]
> A user may mark only **their own** notification as read. An attempt to mark another user's notification as read is rejected by the service layer.

### 5.5 Audit logs

**Base path:** `/api/audit-logs`

| Method | Endpoint | Description | Success |
|:---:|---|---|:---:|
| `GET` | `/api/audit-logs?entityType={type}&entityId={id}` | Retrieve audit entries for one entity, newest first | `200` |

**Required request details**

| Parameter | Description |
|---|---|
| `X-User-Id` (header) | Numeric ID of the acting user |
| `entityType` | Entity type to search, for example `REQUISITION` |
| `entityId` | Numeric ID of the selected entity |

The service layer restricts this operation to users with the **`ADMIN`** or **`FINANCE`** role. The controller returns the results inside the standard `ApiResponse` wrapper.

**Example**

```http
GET /api/audit-logs?entityType=REQUISITION&entityId=1
X-User-Id: 4
```

### 5.6 Milestone 3 implementation and verification tracker

| Area | Endpoint group | Documentation / verification status |
|---|---|---|
| Requisitions | `/api/requisitions/**` | 🟡 Controller routes reviewed; create and submit flow previously tested in the frontend |
| Approvals | `/api/approvals/**` and requisition approval history | 🟡 Controller routes reviewed; complete role-by-role integration test still required |
| Notifications | `/api/notifications/**` | 🟢 Controller routes reviewed; unread-count endpoint tested successfully |
| Audit log | `/api/audit-logs` | 🟡 Controller and `ADMIN`/`FINANCE` restriction reviewed; UI and role-based test still required |
| Purchase orders | `/api/purchase-orders/**` | ⚪ Not included as verified here; confirm against the latest merged controller |
| Reports and dashboard | `/api/reports/**`, `/api/dashboard/**` | ⚪ Not included as verified here; confirm against the latest merged controllers |

> [!WARNING]
> Do not mark an endpoint as integration-tested merely because it appears in this document or in the generated OpenAPI file. Update this tracker after testing the endpoint against the latest merged backend.

### 5.7 Documentation maintenance

When an API changes:

1. Update the controller and DTO implementation.
2. Restart the Spring Boot application.
3. Regenerate `openapi-m3.yaml` from `/v3/api-docs.yaml`.
4. Update the relevant endpoint description and examples in this document.
5. Test the endpoint with the required `X-User-Id` and record the result.