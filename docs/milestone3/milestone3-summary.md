# 📊 Milestone 3 Summary Report

> **Project:** Enterprise Procurement System
> **Milestone 3:** Purchase Orders, Reporting and React Frontend
> **Context:** Infosys Springboard Internship × Vidzai Digital
> **Report owner:** Amar
> **Status:** Implementation and integration summary

---

## 📑 Table of Contents

1. [Executive summary](#1--executive-summary)
2. [Milestone objectives](#2--milestone-objectives)
3. [Scope and team responsibilities](#3--scope-and-team-responsibilities)
4. [System architecture and integration](#4--system-architecture-and-integration)
5. [Major functional modules](#5--major-functional-modules)
6. [Demo roles and workflow](#6--demo-roles-and-workflow)
7. [API and technical documentation](#7--api-and-technical-documentation)
8. [Testing and verification](#8--testing-and-verification)
9. [Frontend setup and execution](#9--frontend-setup-and-execution)
10. [Browser demonstration plan](#10--browser-demonstration-plan)
11. [Quality checklist](#11--quality-checklist)
12. [Conclusion](#12--conclusion)

---

## 1. 🎯 Executive Summary

Milestone 3 extends the Enterprise Procurement System with **purchase-order processing, purchase-order lifecycle tracking, supplier evaluation, analytics and reporting, and a React-based user interface**.

The milestone builds on the earlier requisition and approval workflow. An approved requisition can be used to create a purchase order. The purchase order then moves through its lifecycle, including sending, supplier confirmation, goods receipt, delivery and closure. Reporting features present procurement and budget information, while notifications and audit records help users follow important system activity.

The React application provides the user-facing interface. It uses the Spring Boot REST API and the `X-User-Id` header to identify the acting demo user during this milestone.

This report records the planned scope, team responsibilities, integration flow, documentation and the verification completed so far. It distinguishes confirmed tests from features that still require a complete end-to-end test.

---

## 2. 🏁 Milestone Objectives

1. Enable the creation of purchase orders from approved requisitions.
2. Support the purchase-order lifecycle: sending, confirmation, goods receipt, delivery and closure.
3. Record purchase-order status changes and supplier evaluations.
4. Provide dashboard and reporting views for procurement spend, budgets and supplier performance.
5. Deliver a React frontend for the main procurement workflows.
6. Integrate notifications and audit-log visibility.
7. Prepare API documentation, OpenAPI output, module guides and project setup instructions.
8. Validate the integrated application through API tests and browser-based workflows.

---

## 3. 👥 Scope and Team Responsibilities

| Member | Backend responsibility | Frontend / other responsibility |
|---|---|---|
| **Surya** | M3 foundation, purchase-order creation and reading, shared backend setup | React application skeleton, design kit, layout, user switcher, integration and merging |
| **Shahiti** | Purchase-order lifecycle: send, confirm, receive goods, close, cancel; supplier evaluation | Purchase-order pages and supplier pages |
| **Teja** | Reports and dashboard APIs | Dashboard and reports pages, charts and Postman collection |
| **Amar** | Unread-notification count API and API documentation | Requisition pages, approvals queue, notification bell, audit log, summary report and README section |

The work is divided into modules so that each member can implement their assigned backend and frontend responsibilities while integrating with the shared application.

---

## 4. 🏗️ System Architecture and Integration

The application follows a **client-server architecture**.

| Layer | Technology | Responsibility |
|---|---|---|
| 🖥️ **Frontend** | React · Vite dev server | User interface; shared API client; sends `X-User-Id` header for the selected demo user |
| ⚙️ **Backend** | Spring Boot REST API at `http://localhost:8080/api` | Business rules, data validation, authorization, workflow transitions, persistence |
| 🗄️ **Database** | MySQL | Requisitions, approval steps, notifications, audit records, purchase-order data |

### 4.1 High-level workflow

```mermaid
flowchart TD
    A[Employee creates a requisition] --> B[Requisition is submitted]
    B --> C[Approval workflow]
    C --> D[Requisition is approved]
    D --> E[Procurement officer creates a purchase order]
    E --> F[Purchase order is sent to supplier]
    F --> G[Supplier confirms the order]
    G --> H["Goods are received (possibly in parts)"]
    H --> I[Purchase order is delivered and closed]
    I --> J[Supplier evaluation and budget updates]
    J --> K[Dashboard, reports, notifications and audit records]
```

<details>
<summary>📄 Plain-text version of the workflow (if Mermaid doesn't render)</summary>

```text
Employee creates a requisition
            |
            v
Requisition is submitted
            |
            v
Approval workflow
            |
            v
Requisition is approved
            |
            v
Procurement officer creates a purchase order
            |
            v
Purchase order is sent to supplier
            |
            v
Supplier confirms the order
            |
            v
Goods are received (possibly in parts)
            |
            v
Purchase order is delivered and closed
            |
            v
Supplier evaluation and budget updates
            |
            v
Dashboard, reports, notifications and audit records
```

</details>

> [!NOTE]
> The exact state transitions and permissions are enforced by the backend services.

---

## 5. 🧩 Major Functional Modules

### 5.1 📦 Purchase-order creation and retrieval

The purchase-order module converts an approved requisition into a formal purchase order for an active supplier. The PO contains the relevant item, supplier, tax and total information.

The milestone guide specifies PO numbering in a format such as `PO-2026-00001`. The procurement officer creates and manages purchase orders, subject to backend authorization rules.

### 5.2 🔁 Purchase-order lifecycle

- Send the purchase order.
- Record supplier confirmation.
- Record goods receipts, including **partial receipt**.
- Move the order to delivered when all expected goods have been received.
- Close or cancel the purchase order when permitted.
- Maintain a timeline of status changes.

A partial receipt can move an order to `PARTIALLY_DELIVERED`; completion of the receipt process can move it to `DELIVERED`. Lifecycle changes are recorded in the purchase-order history.

### 5.3 ⭐ Supplier evaluation

After delivery, the workflow includes supplier evaluation. The milestone scope identifies **on-time delivery, quality and price** as evaluation considerations. The supplier's rating is updated based on the evaluation process.

### 5.4 📈 Dashboard and reports

The reporting module provides procurement and budget information for authorized users.

- Spend by department, category or supplier
- Budget utilization
- Supplier scorecards
- Purchase-order status information
- Dashboard summary and charts
- Spend, budget and supplier report views

The dashboard and report pages are assigned to Teja.

> [!WARNING]
> Final figures should be validated against the integrated database and backend report APIs.

### 5.5 📝 Requisitions

Employees and other permitted users view requisitions according to their access level.

- Requisitions list with status filtering
- New requisition form with justification, department, category, needed-by date, priority and item rows
- Requisition detail page with item information and approval history
- Draft saving and submission
- Edit and cancel actions when permitted

The frontend uses the backend requisition APIs for creating, retrieving, submitting and cancelling requisitions.

### 5.6 ✅ Approvals

The approvals interface displays the current user's pending approval queue.

| Decision | Comment |
|---|:---:|
| ✅ Approve | Optional |
| ❌ Reject | **Required** |
| ↩️ Return for changes | **Required** |

The backend checks the user's role, assignment and approval-step state before applying a decision. The requisition detail page also displays the approval history.

### 5.7 🔔 Notifications

The notification component appears in the application top bar. It displays an unread-count badge and a dropdown list of notifications, refreshes the unread count periodically, and supports marking a notification as read.

| Method | Endpoint |
|:---:|---|
| `GET` | `/api/notifications` |
| `GET` | `/api/notifications/unread-count` |
| `PATCH` | `/api/notifications/{id}/read` |

> [!TIP]
> ✅ The unread-count endpoint was successfully tested during integration. With `X-User-Id: 2`, it returned `data.count` equal to `1`. The notification bell was also confirmed working in the running frontend after it was connected to the top bar.

### 5.8 🕵️ Audit log

Authorized users can search audit records by entity type and entity ID.

```http
GET /api/audit-logs?entityType={entityType}&entityId={entityId}
```

The service layer restricts access to users with the `ADMIN` or `FINANCE` role. The backend, rather than the frontend alone, enforces this restriction.

---

## 6. 🎭 Demo Roles and Workflow

| Demo user | Role | Intended milestone use |
|---|---|---|
| **Anita Rao** | `MANAGER` | L1 approval; report access |
| **Karan Mehta** | `MANAGER` | L1 approval for HR |
| **Vikram Das** | `PROCUREMENT_OFFICER` | Create and manage purchase orders; receive goods; evaluate suppliers |
| **Neha Gupta** | `FINANCE` | L3 approval; reports and audit log |
| **System Admin** | `ADMIN` | Administrative access |
| **Rahul Sharma** | `EMPLOYEE` (IT) | Create requisitions and view own requisitions |
| **Priya Nair** | `EMPLOYEE` (HR) | Create requisitions |

The user switcher allows the team to test the application under different demo identities. The backend validates the permissions associated with each acting user.

---

## 7. 📚 API Documentation and Technical Documentation

| File | Purpose |
|---|---|
| `docs/api-spec.md` | Human-readable API conventions, endpoint descriptions and implementation notes |
| `docs/openapi-m3.yaml` | Machine-readable OpenAPI export generated from the running Springdoc endpoint |
| `docs/milestone3/purchase-orders.md` | Purchase-order creation and retrieval |
| `docs/milestone3/po-lifecycle-and-evaluation.md` | PO lifecycle, receipts, timeline and supplier evaluation |
| `docs/milestone3/reports.md` | Reports and dashboard |
| `docs/milestone3/frontend-setup.md` | Frontend project setup |
| `docs/milestone3/frontend-purchase-orders.md` | Purchase-order and supplier screens |
| `docs/milestone3/frontend-requisition-approval.md` | Requisitions, approvals, notifications and audit-log frontend guide |
| `docs/milestone3/milestone3-summary.md` | This milestone summary report |
| `postman/m3/Milestone-3-End-to-End.postman_collection.json` | End-to-end Postman collection (see `postman/m3/README.md`) |
| `README.md` | Project overview and setup instructions, including frontend startup |

> [!NOTE]
> The OpenAPI YAML is generated from the Spring Boot application's `/v3/api-docs.yaml` endpoint. Regenerate it whenever the API contract changes.

---

## 8. 🧪 Testing and Verification

Milestone 3 requires both API-level and browser-level verification.

### 8.1 ✅ Confirmed integration work

| Feature | Verification result |
|---|---|
| Create requisition / save draft | 🟢 Successfully tested |
| Submit requisition | 🟢 Successfully tested as part of the create-and-submit flow |
| Unread notification count API | 🟢 Successfully tested; user ID 2 returned `data.count: 1` |
| Notification bell | 🟢 Confirmed working after integration into the top bar |
| Purchase-order creation, lifecycle, partial and full receipt, evaluation and close | 🟢 Tested in the browser click-through |
| Three-level requisition approval | 🟢 Tested in the browser click-through |
| Dashboard and report numbers against the purchase order | 🟢 Checked |
| Fresh-database run and Milestone 3 Postman collection | 🟢 Run after the final merge |
| API specification update | 📄 Updated with purchase orders, reports and dashboard |
| OpenAPI export | 📄 Generated and placed in the designated documentation folder |
| Frontend requisitions / approvals documentation | 📄 Prepared and placed in the milestone documentation folder |

### 8.2 ⏳ Remaining end-to-end verification

These items are still to be verified or recorded against the latest merged backend and frontend:

- [x] Test the approvals queue with each assigned approver
- [x] Verify purchase-order creation, lifecycle transitions, partial receipts and closure
- [x] Verify supplier evaluation and budget updates
- [x] Verify dashboard and report values against database records
- [x] Run the complete Milestone 3 Postman collection and record the actual result
- [x] Complete the browser click-through test
- [ ] Verify requisition list filters and role-specific visibility
- [ ] Verify requisition detail, approval history, edit and cancel permissions
- [x] Test Reject and Return, including mandatory comments (`ApprovalControllerTest`)
- [ ] Verify notification list refresh and mark-as-read behaviour for multiple demo users
- [x] Verify audit-log access for `ADMIN` and `FINANCE` and rejection for unauthorized roles (`SecurityIntegrationTest`)
- [x] Verify report export (PDF / XLSX) and the supplier-performance report (`ReportControllerTest`)
- [ ] Complete the UI checklist: browser console errors, 1366×768 layout and match with the mockup

> [!CAUTION]
> Do not describe a feature as fully tested solely because its page, endpoint or documentation exists.

---

## 9. ▶️ Frontend Setup and Execution

The React frontend is started separately from the Spring Boot backend.

**Prerequisites**

- Node.js 20 LTS or newer
- npm
- Backend and MySQL database configured and running

**1️⃣ Start the backend**

Open the Spring Boot project in IntelliJ IDEA and run the main application class. The backend should be available at `http://localhost:8080`.

**2️⃣ Start the frontend**

Open a terminal in the project root and run:

```bash
cd frontend
npm install
npm run dev
```

Vite will print the local development URL, normally `http://localhost:5173`.

> [!TIP]
> Keep the backend and frontend running in separate terminals/processes. If the frontend cannot reach the backend, check the API base URL, backend status and CORS configuration.

---

## 10. 🎬 Browser Demonstration Plan

The milestone guide recommends demonstrating the integrated application through the React frontend rather than relying only on Postman.

1. Sign in or select **Rahul Sharma** and create and submit a requisition.
2. Switch to the assigned manager and open the **Approvals** page.
3. Approve the requisition and inspect its approval history.
4. Switch to **Vikram Das** and create a purchase order from the approved requisition.
5. Demonstrate sending, supplier confirmation and partial then full goods receipt.
6. Demonstrate supplier evaluation and purchase-order closure.
7. Switch to **Neha Gupta** and open the dashboard, reports and audit log.
8. Return to the requester and demonstrate the notification bell and unread-count behaviour.

> [!NOTE]
> Use the project's fake/demo data. Capture screenshots of the important pages and test results for the review presentation.

---

## 11. ☑️ Quality Checklist

Before the milestone review, check:

- [ ] No browser console errors or unexpected error pages
- [ ] Lists display loading and empty states
- [ ] Actions show clear success or error feedback
- [ ] Monetary values use the Indian Rupee format with Indian number grouping
- [ ] Dates use a consistent readable format
- [ ] Actions unavailable to the current role or record status are not presented as available
- [ ] Works at 1366 × 768 without unwanted horizontal scrolling
- [ ] Frontend is visually consistent with the agreed design mockup
- [ ] Backend remains responsible for all authorization and workflow validation

---

## 12. 🏆 Conclusion

Milestone 3 brings together procurement operations and the React user interface. It extends the system beyond requisition and approval handling by adding the purchase-order lifecycle, supplier evaluation, reporting and audit-related workflows.

The assigned requisition, approval, notification and audit frontend work is documented separately in [`frontend-requisition-approval.md`](frontend-requisition-approval.md). The API specification and OpenAPI export provide the corresponding API reference.

The end-to-end click-through (requisition, three-level approval, purchase order, receipts, evaluation, close, dashboard and reports) and the fresh-database Postman run have been completed. The remaining checks listed in section 8.2 should be recorded before the team presents the milestone as fully verified.