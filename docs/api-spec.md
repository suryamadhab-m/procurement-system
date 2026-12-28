# 📘 Milestone 4 API Reference – Enterprise Procurement System

> **Base URL:** `http://localhost:8080`  
> **Swagger UI:** <http://localhost:8080/swagger-ui.html>

## 📑 Contents

- [Signing in](#-signing-in)
- [Automation](#-automation)
- [Authentication](#-authentication)
- [Requisitions](#-requisitions)
- [Approvals](#-approvals)
- [Purchase orders](#-purchase-orders)
- [Supplier portal](#-supplier-portal)
- [Catalog and suppliers](#️-catalog-and-suppliers)
- [Dashboard and reports](#-dashboard-and-reports)
- [Notifications and audit](#-notifications-and-audit)
- [Users and master data](#-users-and-master-data)
- [Purchase requests](#-purchase-requests)
- [System](#️-system)

## 🔑 Signing in

1. `POST /api/auth/login` with email and password. With OTP on, it returns a `challengeId`.
2. `POST /api/auth/verify-otp` with that ID and the emailed six-digit code. It returns the token.
3. Send `Authorization: Bearer <token>` on every protected call. The token lasts 8 hours by default.

A code lasts 5 minutes, allows 5 tries and can be resent after 30 seconds.

| Code | Meaning |
|:---:|---|
| `401` | Not signed in: token or code missing, wrong or expired |
| `403` | Signed in, but your role may not do this |
| `404` | Not found, or another supplier's record |
| `409` | Action not allowed at the current step |

## 🤖 Automation

When the final approval is saved, the system chooses a supplier, creates the purchase order with 18% GST, marks it `SENT` and notifies the supplier. If no supplier stocks every item, Procurement is asked to create the order by hand.

Selection score: 40% price, 30% rating, 20% on-time record, 10% delivery time.

**Order journey:** `SENT` → `CONFIRMED` → `PROCESSING` → `DISPATCHED` → `PARTIALLY_DELIVERED` / `DELIVERED` → `CLOSED`

## 🔐 Authentication

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **POST** | `/api/auth/login` | Check email and password; sends a code when OTP is on | email, password |
| **POST** | `/api/auth/verify-otp` | Verify the six-digit code and get the token | challengeId, code |
| **POST** | `/api/auth/resend-otp` | Resend the code (30-second cooldown) | challengeId |
| **POST** | `/api/auth/forgot-password` | Request a password-reset code | email |
| **POST** | `/api/auth/reset-password` | Reset the password with the code | email, code, newPassword |
| **GET** | `/api/auth/me` | The signed-in user | – |

## 📝 Requisitions

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/requisitions` | List requisitions you can see | query: status |
| **POST** | `/api/requisitions` | Create a draft | title, justification, categoryId, priority, neededBy, items |
| **GET** | `/api/requisitions/{id}` | Get one requisition | – |
| **PUT** | `/api/requisitions/{id}` | Update a draft or returned requisition | title, justification, categoryId, priority, neededBy, items |
| **POST** | `/api/requisitions/{id}/submit` | Submit for approval | – |
| **POST** | `/api/requisitions/{id}/cancel` | Cancel an eligible requisition | – |

## ✅ Approvals

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/approvals/pending` | My approval queue, oldest deadline first | – |
| **POST** | `/api/approvals/{stepId}/approve` | Approve a pending step | comments (optional) |
| **POST** | `/api/approvals/{stepId}/reject` | Reject the requisition | comments (required) |
| **POST** | `/api/approvals/{stepId}/return` | Return to the requester | comments (required) |
| **GET** | `/api/requisitions/{id}/approval-history` | Every approval level and who acted | – |

## 📦 Purchase orders

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/purchase-orders` | List orders, newest first | query: status |
| **POST** | `/api/purchase-orders` | Create from an approved requisition (Procurement, Admin) | requisitionId, supplierId, expectedDeliveryDate, paymentTerms, deliveryAddress, items |
| **GET** | `/api/purchase-orders/{id}` | Get one order | – |
| **PATCH** | `/api/purchase-orders/{id}/status` | Change order status | status, remarks |
| **GET** | `/api/purchase-orders/{id}/timeline` | Order timeline | – |
| **POST** | `/api/purchase-orders/{id}/receipts` | Receive goods | items: poItemId, quantityReceived |
| **POST** | `/api/purchase-orders/{id}/reminder` | Send a reminder | – |
| **POST** | `/api/purchase-orders/{id}/evaluation` | Evaluate the supplier | onTimeScore, qualityScore, priceScore (1 to 5), remarks |

## 🏭 Supplier portal

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/supplier-portal/orders` | My supplier's orders | query: status |
| **GET** | `/api/supplier-portal/orders/{id}` | One of my orders (404 for another supplier's) | – |
| **POST** | `/api/supplier-portal/orders/{id}/accept` | Accept a sent order | – |
| **POST** | `/api/supplier-portal/orders/{id}/processing` | Start processing a confirmed order | – |
| **POST** | `/api/supplier-portal/orders/{id}/dispatch` | Dispatch a processing order | trackingReference |
| **POST** | `/api/supplier-portal/orders/{id}/deliveries` | Record part or full delivery | lines: poItemId, quantityReceived |
| **GET** | `/api/supplier-portal/catalog` | My catalog | – |
| **PATCH** | `/api/supplier-portal/catalog/{id}` | Update my price, stock and lead time | unitPrice, availableQty, leadTimeDays |
| **GET** | `/api/supplier/orders` | List the signed-in supplier's orders | – |
| **GET** | `/api/supplier/orders/{id}` | Get one of the supplier's orders | – |

## 🗂️ Catalog and suppliers

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/catalog` | Catalog items, for staff | query: categoryId, supplierId |
| **POST** | `/api/catalog` | Add an item (Procurement, Admin) | supplierId, categoryId, itemName, unit, unitPrice, availableQty, leadTimeDays, active |
| **PUT** | `/api/catalog/{id}` | Update an item (Procurement, Admin) | same fields as adding |
| **GET** | `/api/catalog/items` | Item name suggestions | query: categoryId |
| **GET** | `/api/suppliers` | List suppliers | query: status, categoryId |
| **POST** | `/api/suppliers` | Register a supplier (Procurement, Admin) | legalName, email, categoryIds, contact, tax and address details |
| **GET** | `/api/suppliers/{id}` | Get one supplier | – |
| **PUT** | `/api/suppliers/{id}` | Update a supplier (not blacklisted ones) | same fields as registering |
| **PATCH** | `/api/suppliers/{id}/status` | Verify, suspend or blacklist | status, remarks |
| **GET** | `/api/categories` | Active categories | – |
| **POST** | `/api/categories` | Create a category (Admin) | code, name, description |

## 📊 Dashboard and reports

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/dashboard/summary` | Counts, spend, budget and recent orders | – |
| **GET** | `/api/dashboard/live-orders` | Open orders and delivery progress (Procurement, Finance, Admin, Manager) | – |
| **GET** | `/api/reports/spend` | Spend report | query: groupBy, from, to |
| **GET** | `/api/reports/supplier-performance` | Supplier scorecards | – |
| **GET** | `/api/reports/budget-utilization` | Budget use this fiscal year | – |
| **GET** | `/api/reports/{type}/export` | Download as PDF or XLSX | query: format, groupBy, from, to |

## 🔔 Notifications and audit

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/notifications` | My notifications | – |
| **GET** | `/api/notifications/unread-count` | Unread count | – |
| **PATCH** | `/api/notifications/{id}/read` | Mark one as read | – |
| **GET** | `/api/audit-logs` | History of one record (Admin, Finance) | query: entityType, entityId |

## 👥 Users and master data

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/users` | List users | – |
| **GET** | `/api/users/{id}` | Get one user | – |
| **POST** | `/api/admin/users` | Create a user (Admin) | employeeCode, fullName, email, password, departmentId, managerId, roles |
| **PUT** | `/api/admin/users/{id}/roles` | Replace a user's roles (Admin) | roles |
| **GET** | `/api/master/roles` | Roles | – |
| **GET** | `/api/master/departments` | Departments | – |
| **GET** | `/api/master/categories` | Categories | – |
| **GET** | `/api/master/suppliers` | Suppliers | – |

## 🧾 Purchase requests

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/purchase-requests` | List requests | – |
| **POST** | `/api/purchase-requests` | Create a request | requesterName, department, itemName, category, quantity, estimatedPrice, justification |
| **GET** | `/api/purchase-requests/{id}` | Get one request | – |
| **PUT** | `/api/purchase-requests/{id}` | Update a pending request | same fields as creating |
| **PATCH** | `/api/purchase-requests/{id}/status` | Approve, reject or cancel | status |

## ⚙️ System

| Method | Endpoint | What it does | Input |
|:---:|---|---|---|
| **GET** | `/api/system/status` | Database and schema check | – |