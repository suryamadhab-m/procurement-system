# 🖥️ Frontend – Requisitions, Approvals, Notifications & Audit Log

> **Project:** Enterprise Procurement System · **Milestone:** 3
> **Module owner:** Amar
> **Frontend stack:** React · React Router · Axios · Tailwind CSS
> **Backend:** Spring Boot REST API
> **Base API URL:** `http://localhost:8080/api`

---

## 📑 Table of Contents

1. [Overview](#1--overview)
2. [Frontend structure](#2--frontend-structure)
3. [API client and user context](#3--api-client-and-user-context)
4. [Requisitions](#4--requisitions)
5. [Approvals](#5--approvals)
6. [Notification bell](#6--notification-bell)
7. [Audit log](#7--audit-log)
8. [Error handling and user feedback](#8--error-handling-and-user-feedback)
9. [Role-based behaviour and security](#9--role-based-behaviour-and-security)
10. [Verification record](#10--verification-record)
11. [Files covered](#11--files-covered)

---

## 1. 🧭 Overview

This document describes the Milestone 3 frontend work for **requisitions, approval processing, notifications and audit-log viewing**. These screens connect the React application to the Spring Boot backend and use the currently selected demo user to identify the acting user.

The frontend uses a shared Axios client. The client sends the `X-User-Id` header from the selected user context/local storage and unwraps successful responses from the standard API response object.

> [!NOTE]
> **Authentication:** The current milestone uses the `X-User-Id` demo-user header. JWT authentication is planned for a later milestone; this document does not describe JWT as the current authentication mechanism.

---

## 2. 🗂️ Frontend structure

```text
frontend/
└── src/
    ├── api/
    │   ├── client.js
    │   ├── requisitions.js
    │   └── approvals.js
    ├── components/
    │   └── layout/
    │       ├── NotificationBell.jsx
    │       └── Topbar.jsx
    └── pages/
        ├── Requisitions.jsx
        ├── RequisitionNew.jsx
        ├── RequisitionDetail.jsx
        ├── Approvals.jsx
        └── AuditLog.jsx
```

The pages reuse common UI components such as `PageHeader`, `Button`, `Card`, `DataTable`, `FilterChips`, `StatusBadge` and the toast context.

---

## 3. 🔌 API client and user context

### 3.1 Shared API client

`src/api/client.js` creates a shared Axios instance with the backend base URL:

```js
const api = axios.create({
  baseURL: "http://localhost:8080/api"
});
```

A **request interceptor** reads the selected demo user's ID from local storage and adds it as `X-User-Id`. This allows the backend to process requests as the selected user.

The client also provides two common helpers:

| Helper | What it does |
|---|---|
| `unwrap(response)` | Returns the `data` property from the standard success response |
| `errorMessage(error)` | Returns the backend error message when available, otherwise a general backend-connection message |

Pages use these helpers to keep API handling consistent.

### 3.2 User context

Pages that need the acting user's ID obtain the current user through the shared user context. The **user switcher** is used during development and role-based testing to change the demo user.

---

## 4. 📝 Requisitions

### 4.1 Requisitions list — `pages/Requisitions.jsx`

Displays the purchase requests visible to the current user.

**Main functions**

- Loads requisitions through `listRequisitions(userId, status)`.
- Status filters: **All, Draft, Pending Manager, Pending Procurement, Pending Finance, Approved, Rejected, Returned, Cancelled**.
- Client-side search across PR number, title, department and category.
- Shows PR number, title, department, category, total amount, priority, status and needed-by date.
- Formats money in Indian Rupees and formats dates for display.
- Opens the requisition's detail page when a row is selected.
- Provides a **New Requisition** action and a **Clear Filters** action when filters are active.
- Shows loading and empty states through the shared table component.

> [!NOTE]
> The page uses the backend's user-specific visibility rules rather than independently deciding which requisitions a role is allowed to see.

### 4.2 Create requisition — `pages/RequisitionNew.jsx`

A form for creating a purchase request.

| Level | Fields |
|---|---|
| **Requisition** | Title · Business justification · Department · Category · Priority (Low / Medium / High) · Needed-by date |
| **Item** | Item name · Specification · Quantity · Unit · Estimated unit price · Preferred supplier (optional) |

Department, category and active supplier options are loaded from the backend master-data endpoints.

The form supports adding item rows and removing rows while retaining at least one item. It calculates the estimated total (**quantity × estimated unit price**) and displays it in Indian Rupees.

**Validation and actions**

- Required requisition fields are checked before saving.
- Item name, unit and valid item details are checked before submission.
- Quantity is sent as an integer, and the request uses the backend DTO field `estimatedUnitPrice`.
- **Save Draft** creates a draft requisition.
- **Submit** creates the requisition and submits it for approval.
- On success, the user is taken to the requisition detail page.
- API errors are displayed through the shared toast notification system.

**API functions:** `createRequisition(userId, data)` · `submitRequisition(userId, id)`

### 4.3 Requisition detail — `pages/RequisitionDetail.jsx`

Loads the selected requisition and its approval history.

It displays the main information, item details, status and approval-step information. The approval history is retrieved through `getApprovalHistory(requisitionId)` and shown as a sequence of approval steps.

The page includes actions for **submitting** and **cancelling** an eligible requisition. Cancellation is confirmed through an on-screen dialog before the request is sent.

**API functions used**

```js
getRequisition(userId, id)
getApprovalHistory(requisitionId)
submitRequisition(userId, id)
cancelRequisition(userId, id)
```

> [!NOTE]
> The backend remains responsible for deciding whether a state transition is permitted.

---

## 5. ✅ Approvals

### 5.1 Approval queue — `pages/Approvals.jsx`

Retrieves the current user's pending approval items using `listPendingApprovals(userId)`.

| Action | Behaviour | Comment |
|---|---|:---:|
| ✅ **Approve** | Approves the pending step | Optional |
| ❌ **Reject** | Rejects the pending step | **Required** |
| ↩️ **Return** | Returns the requisition for changes | **Required** |

A decision dialog collects the comment and confirms the selected action. The page validates that reject and return include a comment before calling the API. After a successful decision, the queue is refreshed and a toast message is shown.

**API functions**

```js
listPendingApprovals(userId)
approveStep(userId, stepId, comments)
rejectStep(userId, stepId, comments)
returnStep(userId, stepId, comments)
```

Each decision request sends the acting user's `X-User-Id` header. The backend validates the approver's role, assignment and approval-step state.

> [!IMPORTANT]
> The frontend does not replace these backend authorization checks.

### 5.2 Approval history

The requisition detail page requests the approval history for a requisition, so the requester or permitted viewer can inspect the recorded approval steps and their statuses.

```http
GET /api/requisitions/{id}/approval-history
```

The exact access rules are enforced by the backend. Refer to [`docs/api-spec.md`](docs/api-spec.md) for the current endpoint contract.

---

## 6. 🔔 Notification bell

### 6.1 Component — `components/layout/NotificationBell.jsx`

Designed to appear in the application top bar.

**Features**

- 🔴 Unread-count badge
- 📋 Dropdown containing the user's notifications
- 🕒 Notification message and timestamp
- 👁️ Visual distinction between read and unread notifications
- 👆 Click marks an unread notification as read
- 🔗 Navigates to the related requisition or purchase-order page when the reference type is supported
- 🔄 Automatic unread-count refresh every **30 seconds**

**Endpoints called**

| Method | Endpoint | Purpose |
|:---:|---|---|
| `GET` | `/api/notifications/unread-count` | Fetch the current unread count |
| `GET` | `/api/notifications` | Fetch the notification list |
| `PATCH` | `/api/notifications/{id}/read` | Mark one notification as read |

The component sends `X-User-Id` with the requests. When a notification is opened, it updates its local read state after the mark-as-read request and navigates to the referenced record.

### 6.2 Unread count response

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

The count shown in the bell is read from `data.count`.

> [!TIP]
> ✅ **Integration verification:** The unread-count endpoint was tested successfully with `X-User-Id: 2`; the response returned `data.count: 1`. The notification bell was also confirmed working in the running frontend after it was connected to the top bar.

---

## 7. 🕵️ Audit log

### 7.1 Audit log page — `pages/AuditLog.jsx`

Lets an authorized user search audit records for a particular entity.

| Search field | Required |
|---|:---:|
| Entity type | ✅ |
| Entity ID | ✅ |

Both fields are required before the search is submitted. The page calls the backend endpoint, displays the returned records in a table, and includes a **Clear** action to reset the search.

```http
GET /api/audit-logs?entityType={entityType}&entityId={entityId}
```

The backend service restricts access to users with the **`ADMIN`** or **`FINANCE`** role.

> [!WARNING]
> The frontend must not be treated as the security boundary; the backend performs the actual authorization check.

The page describes the records as important actions, newest first. The backend query determines the returned ordering.

---

## 8. 🧯 Error handling and user feedback

1. API calls are made through the shared Axios client or the dedicated API modules.
2. Successful responses are unwrapped using the shared helper.
3. API errors are converted to readable messages using `errorMessage`.
4. Toast messages communicate success or failure.
5. Loading and busy states prevent confusing duplicate actions while requests are being processed.
6. Empty states guide the user when there are no records to display.

---

## 9. 🔐 Role-based behaviour and security

The application uses the selected demo user's ID in the `X-User-Id` header during this milestone.

**The backend is responsible for enforcing:**

- [x] Which requisitions a user may view or modify
- [x] Whether a user may submit or cancel a requisition
- [x] Whether an approver is assigned to an approval step
- [x] Whether an approval step is still pending
- [x] Whether comments are required for reject and return decisions
- [x] Whether the user has permission to view audit records

The user switcher supports manual testing with the project's demo users. The Milestone 3 guide describes the approval sequence using **Rahul** as requester and **Anita**, **Vikram** and **Neha** as approvers.

---

## 10. 🧪 Verification record

Separates confirmed integration work from items that still require a complete end-to-end test.

| Feature | Status | Notes |
|---|:---:|---|
| Requisitions list | 🟡 | Implemented in source; verify filters and role-specific visibility against the latest backend |
| Create requisition and save draft | 🟢 | Successfully tested during frontend integration |
| Submit requisition | 🟢 | Successfully tested as part of the create-and-submit flow |
| Requisition detail and approval history | 🟡 | Implemented in source; complete data and permission checks remain to be recorded |
| Approvals queue | 🟡 | Implemented in source; test each approver role and all three decisions |
| Notification unread-count API | 🟢 | Successfully tested; `X-User-Id: 2` returned count `1` |
| Notification bell | 🟢 | Confirmed working in the running frontend after top-bar integration |
| Audit log page | 🟡 | Implemented in source; verify with ADMIN and FINANCE users and confirm denial for other roles |

**Legend:** 🟢 verified · 🟡 implemented, awaiting full test

### ✔️ Suggested final click-through test

- [ ] 1. Select an employee demo user.
- [ ] 2. Open **Requisitions** and create a request with at least one item.
- [ ] 3. Save it as a draft and confirm it appears in the list.
- [ ] 4. Open the draft and submit it for approval.
- [ ] 5. Switch to the assigned manager/approver and open **Approvals**.
- [ ] 6. Test **Approve**, **Reject** and **Return** using suitable test records. Enter comments for Reject and Return.
- [ ] 7. Open the notification bell and verify the unread badge, dropdown and mark-as-read behaviour.
- [ ] 8. Switch to an `ADMIN` or `FINANCE` user and search the audit log using a valid entity type and ID.
- [ ] 9. Switch to a non-authorized role and verify that the backend rejects an audit-log request.

> [!CAUTION]
> Use test/demo data only. Record the actual result of each test before marking the corresponding feature as fully verified.

---

## 11. 📁 Files covered

| File | Responsibility |
|---|---|
| `src/api/client.js` | Shared Axios client, user header, response unwrapping and error messages |
| `src/api/requisitions.js` | Requisition API functions |
| `src/api/approvals.js` | Approval and approval-history API functions |
| `src/pages/Requisitions.jsx` | Requisition list, filters and search |
| `src/pages/RequisitionNew.jsx` | Requisition creation, validation, item rows and submission |
| `src/pages/RequisitionDetail.jsx` | Requisition details, approval history and available actions |
| `src/pages/Approvals.jsx` | Pending approval queue and decision actions |
| `src/components/layout/NotificationBell.jsx` | Notification badge, dropdown, polling and mark-as-read |
| `src/components/layout/Topbar.jsx` | Top-bar placement of the notification component |
| `src/pages/AuditLog.jsx` | Entity-based audit-log search and display |

---

*Document status: Milestone 3 frontend implementation documentation. Verification status is intentionally recorded feature by feature; implementation in source code alone is not treated as proof of a completed end-to-end test.*