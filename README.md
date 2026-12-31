# 🏢 Enterprise Procurement System

**Infosys Springboard Internship – Vidzai Digital**

![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![Hibernate](https://img.shields.io/badge/Hibernate-Spring%20Data%20JPA-59666C?logo=hibernate&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)
![OpenAPI](https://img.shields.io/badge/Swagger-OpenAPI-85EA2D?logo=swagger&logoColor=black)
![React](https://img.shields.io/badge/React-Vite-61DAFB?logo=react&logoColor=black)

> **Stack:** Java 17 · Spring Boot 3.5 · Spring Security (JWT + email OTP) · Hibernate / Spring Data JPA · MySQL 8 · Swagger/OpenAPI · React · Vite · Docker

---

## 🚦 Project Status

| Milestone | Status | Scope |
|---|:---:|---|
| **Milestone 1** | ✅ Done | Foundation, schema, Purchase Request module |
| **Milestone 2** | ✅ Done | Suppliers, requisitions, 3-level approval workflow, users / audit / notifications |
| **Milestone 3** | ✅ Done | Purchase orders, reporting, React frontend and integration |
| **Milestone 4** | ✅ Done | Automatic supplier selection and PO, supplier portal, live dashboard, JWT + email OTP, Docker |
| **Final phase** | ✅ Done | Complaints, invoices and payments, returns, quotations (RFQ), PO chat, Admin users screen, supplier reject → [details](#-added-in-the-final-phase) |

### 📚 Quick links

- ➡️ **Milestone 2 summary:** [`milestone2-summary.md`](docs/milestone2/milestone2-summary.md)
- ➡️ **Milestone 3 summary:** [`milestone3-summary.md`](docs/milestone3/milestone3-summary.md)
- ➡️ **Milestone 4 summary:** [`milestone4-summary.md`](docs/milestone4/milestone4-summary.md)
- ➡️ **Final-phase additions:** [`mentor-additions.md`](docs/milestone4/mentor-additions.md)
- ➡️ **User guide:** [`user-guide.md`](docs/milestone4/user-guide.md)
- ➡️ **Purchase Request APIs** (Milestone 1 task): [`purchase-request-module.md`](docs/purchase-request-module.md)

---

## 📑 Table of Contents

1. [Install these (one time)](#1--install-these-one-time)
2. [Open the project](#2--open-the-project)
3. [Point it at your MySQL](#3--point-it-at-your-mysql)
4. [Run the backend](#4--run-the-backend)
5. [Push to GitHub](#5--push-to-github)
6. [Troubleshooting](#-troubleshooting)
7. [Project structure](#-project-structure)
8. [Database at a glance](#-database-at-a-glance-22-tables)
9. [Milestone 2: Procurement workflow](#-milestone-2-procurement-workflow)
10. [Milestone 3: Purchase orders, reporting and React frontend](#-milestone-3-purchase-orders-reporting-and-react-frontend)
11. [Milestone 4: Automation, supplier portal, security and Docker](#-milestone-4-automation-supplier-portal-security-and-docker)
12. [Contributors](#-contributors)

---

## 1. 🧰 Install these (one time)

| Tool | Version | Notes |
|---|---|---|
| ☕ **JDK** | 17 (Eclipse Temurin) | <https://adoptium.net> — tick **"Set JAVA_HOME"** in the installer |
| 🧠 **IntelliJ IDEA** | Community edition | Comes with Maven built in |
| 🐬 **MySQL** | 8.0 Community | In the MySQL Installer, choose **Server + Workbench**. Remember the root password |
| 🌿 **Git** | latest | |
| 🟢 **Node.js** | 20 LTS or newer | Required for the React frontend |
| 💙 **Visual Studio Code** | latest | Recommended for frontend development |
| 📮 **Postman** | optional | Swagger UI already lets you test the APIs |

To check, open a **new** terminal and run:

```bash
java -version
node -v
npm -v
```

> [!TIP]
> Java should print `17.x` and Node.js should print `v20` or newer.

---

## 2. 📂 Open the project

1. Unzip the project, then in IntelliJ go to **File → Open** and select the `procurement-system` folder.
2. Wait for Maven to download the dependencies (bottom-right progress bar, first time only).
3. If IntelliJ asks, set **Project SDK = 17** and **Enable annotation processing** (needed by Lombok).

---

## 3. 🔑 Point it at your MySQL

Open `src/main/resources/application.properties` and change the password on this line to your MySQL root password:

```properties
spring.datasource.password=${DB_PASSWORD:root}
```

*(Or leave the file alone and set an environment variable `DB_PASSWORD`.)*

> [!NOTE]
> You do **not** need to create the database. `createDatabaseIfNotExist=true` creates `procurement_db` on first run.

---

## 4. ▶️ Run the backend

Right-click `ProcurementApplication.java` and choose **Run**. On startup:

- `schema.sql` creates all **32 tables**.
- `data.sql` loads roles, departments, categories, approval rules and budgets.

Then open:

| URL | What you should see |
|---|---|
| <http://localhost:8080/api/system/status> | `"schemaReady": true`, `"tablesPresent": "32/32"` |
| <http://localhost:8080/swagger-ui.html> | Swagger UI with the available APIs |
| <http://localhost:8080/api/master/departments> | 5 departments read through Hibernate |
| <http://localhost:8080/actuator/health> | `"status": "UP"` |

In MySQL Workbench, `procurement_db` will show all 32 tables. To get an ER diagram for your documentation, use **Database → Reverse Engineer**.

### 🧪 No MySQL yet?

Run with the in-memory **H2** database instead:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

In IntelliJ you can instead set **Active profiles = `h2`** in the run configuration.
H2 console: <http://localhost:8080/h2-console> (JDBC URL `jdbc:h2:mem:procurement_db`, user `sa`).

### ✅ Backend tests

```bash
mvn test
```

The existing Milestone 2 test suite contains **35 JUnit tests** (H2 in-memory, MockMvc) covering the schema, approval engine, approval and requisition APIs, users, audit and notifications.

> [!NOTE]
> Run the test command on the current branch to confirm the latest result.

---

## 5. 🐙 Push to GitHub

> [!NOTE]
> The project brief is not included in this repository. Never commit `.env`, passwords or the JWT secret.

```bash
git init
git add .
git commit -m "Milestone 1: project setup and procurement database schema"
git branch -M main
git remote add origin https://github.com/<your-username>/procurement-system.git
git push -u origin main
```

---

## 🩺 Troubleshooting

| Error | Fix |
|---|---|
| `Access denied for user 'root'` | Wrong password in `application.properties` |
| `Communications link failure` | MySQL service not running. Start **MySQL80** in Windows Services |
| `Port 8080 was already in use` | Change `server.port` in `application.properties` |
| Lombok getters *"cannot find symbol"* | IntelliJ → Settings → Build → Compiler → Annotation Processors → **Enable** |

---

## 🗂️ Project structure

```text
src/main/java/com/vidzai/procurement
├── config/        OpenAPI (Swagger) configuration
├── controller/    REST endpoints
├── service/       Business logic
├── repository/    Spring Data JPA repositories
├── entity/        Hibernate entities (mapped to schema.sql tables)
├── dto/           Request/response objects
└── exception/     Global JSON error handling

src/main/resources
├── schema.sql     22-table MySQL schema (single source of truth)
├── data.sql       Master/seed data
└── application.properties

frontend/
└── src/
    ├── api/        Shared API client and API modules
    ├── components/ Reusable layout and UI components
    └── pages/      React application pages

docs/
├── milestone2/   Milestone 2 module documentation
└── milestone3/   Milestone 3 module documentation
```

---

## 🗄️ Database at a glance (32 tables)

| Group | Tables |
|---|---|
| 👥 Users & organisation | `roles`, `departments`, `users`, `user_roles` |
| 🏭 Module 1 – Master data | `categories`, `suppliers`, `supplier_categories` |
| ✅ Module 2 – Workflow | `approval_rules`, `budgets`, `purchase_requisitions`, `requisition_items`, `approval_steps` |
| 📦 Module 3 – Purchase orders | `purchase_orders`, `po_items`, `po_status_history`, `supplier_performance` |
| 🔔 Module 5 – Audit & alerts | `audit_logs`, `notifications` |
| 🤖 Milestone 4 – Catalog, supplier logins, OTP | `supplier_products`, `supplier_users`, `otp_codes` |
| 🧾 Final phase – payments, returns, quotations | `invoices`, `goods_returns`, `rfqs`, `rfq_quotes`, `rfq_quote_lines` |
| 💬 Final phase – complaints, chat, settings | `complaints`, `po_messages`, `supplier_exit_requests`, `approval_delegations`, `app_settings` |
| 📝 Purchase Request module (built) | `purchase_requests` |

> [!NOTE]
> **Seeded approval chain:** Manager (all) → Procurement review (all) → Finance (≥ ₹1,00,000). You can change it in `approval_rules` without touching code.

---

## 🔄 Milestone 2: Procurement workflow

| Module | Owner | Base path | Guide |
|---|---|---|---|
| Supplier management | Shahiti | `/api/suppliers`, `/api/categories` | [`supplier-management.md`](docs/milestone2/supplier-management.md) |
| Requisition workflow | Teja | `/api/requisitions` | [`requisition-workflow.md`](docs/milestone2/requisition-workflow.md) |
| Approval engine and APIs | Surya | `/api/approvals`, `/api/requisitions/{id}/approval-history` | [`approval-engine.md`](docs/milestone2/approval-engine.md), [`approval-api.md`](docs/milestone2/approval-api.md) |
| Users, audit log, notifications | Amar | `/api/users`, `/api/admin/users`, `/api/audit-logs`, `/api/notifications` | [`users-audit-notifications.md`](docs/milestone2/users-audit-notifications.md) |

> [!IMPORTANT]
> **Who is acting:** In Milestone 2 and 3 the acting user came from the `X-User-Id` header. **Since Milestone 4 every API uses a JWT** (`Authorization: Bearer <token>`); see [security.md](docs/milestone4/security.md).

### 🎭 Demo users (fake data from `data.sql`)

| ID | Name | Role |
|:---:|---|---|
| `1` | Anita Rao | Manager (Level 1) |
| `3` | Vikram Das | Procurement officer (Level 2) |
| `4` | Neha Gupta | Finance (Level 3) |
| `6` | Rahul Sharma | Employee |

### 🧪 End-to-end test

Import [`Milestone-2-End-to-End.postman_collection.json`](postman/m2/Milestone-2-End-to-End.postman_collection.json) into Postman and run the whole collection with the app running.

**Expected: 122/122 passed** → [run summary](postman/results/m2-e2e-run-summary.png)

---

## 🚀 Milestone 3: Purchase orders, reporting and React frontend

Milestone 3 extends the procurement workflow with **purchase-order processing, goods receipt, supplier evaluation, analytics and a React frontend**.

### ✨ Main features

| Module | Responsibility | Main functionality |
|---|---|---|
| Purchase orders | Surya | Create purchase orders from approved requisitions and retrieve purchase-order details |
| Purchase-order lifecycle | Shahiti | Send, confirm, receive goods, partial/full delivery, close and cancel purchase orders |
| Supplier evaluation | Shahiti | Record supplier performance after delivery |
| Dashboard and reports | Teja | Spend, budget, supplier and purchase-order reporting |
| Requisitions and approvals UI | Amar | Requisition list, creation, detail, approval queue and approval decisions |
| Notifications and audit UI | Amar | Notification bell, unread count, mark-as-read and audit-log search |
| API documentation | Amar | API specification and OpenAPI export |
| Postman collection | Teja | End-to-end Milestone 3 collection in `postman/m3/` |

### 📚 Milestone 3 documentation

- [Milestone 3 summary](docs/milestone3/milestone3-summary.md)
- [Purchase-order creation](docs/milestone3/purchase-orders.md)
- [Purchase-order lifecycle and supplier evaluation](docs/milestone3/po-lifecycle-and-evaluation.md)
- [Reports and dashboard](docs/milestone3/reports.md)
- [Frontend setup](docs/milestone3/frontend-setup.md)
- [Frontend purchase orders and suppliers](docs/milestone3/frontend-purchase-orders.md)
- [Frontend requisitions and approvals](docs/milestone3/frontend-requisition-approval.md)
- [API specification](docs/api-spec.md)
- [OpenAPI YAML export](docs/openapi-m3.yaml)
- [Milestone 3 Postman collection](postman/m3/README.md)

### 💻 Start the React frontend

Keep the Spring Boot backend running at <http://localhost:8080>. Open a **second terminal** in the project root and run:

```bash
cd frontend
npm install
npm run dev
```

Vite prints the frontend URL in the terminal. The default is <http://localhost:5173>.

> [!TIP]
> Since Milestone 4 the frontend signs in with email, password and an emailed code (JWT). Keep both backend and frontend running while testing.

### 🧭 API and workflow notes

| Area | Path |
|---|---|
| Requisitions | `/api/requisitions` |
| Approvals | `/api/approvals` |
| Notifications | `/api/notifications` |
| Unread count | `/api/notifications/unread-count` |
| Audit log | `/api/audit-logs` |
| Purchase orders | `/api/purchase-orders` |
| PO status, receipts, timeline, evaluation, reminder | `/api/purchase-orders/{id}/status`, `/receipts`, `/timeline`, `/evaluation`, `/reminder` |
| Reports | `/api/reports/spend`, `/budget-utilization`, `/supplier-performance`, `/{type}/export` |
| Dashboard | `/api/dashboard/summary` |

- OpenAPI YAML is generated by the running Spring Boot application at `/v3/api-docs.yaml`.
- Audit-log access is restricted by the backend to `ADMIN` and `FINANCE` users.

### 🔍 Verification status

| Item | Status |
|---|:---:|
| Requisition draft creation and submit flow | 🟢 Tested |
| Three-level approval (Manager, Procurement, Finance) | 🟢 Tested in the browser click-through |
| Unread notification count endpoint | 🟢 Tested |
| Notification bell (after top-bar integration) | 🟢 Confirmed working |
| Purchase-order creation, lifecycle, receipts, evaluation and close | 🟢 Tested in the browser click-through |
| Dashboard and report numbers matched the purchase order | 🟢 Checked |
| Fresh-database run and Milestone 3 Postman collection | 🟢 Run after the final merge |
| Reject / Return decisions and audit-log authorization | 🟢 Tested (`ApprovalControllerTest`, `GoodsReturnTest`, `SecurityIntegrationTest`) |
| Report export (PDF / XLSX) and supplier-performance report | 🟢 Tested (`ReportControllerTest`: valid PDF and XLSX files) |
| Full UI quality checklist (console, 1366×768, mockup match) | ⏳ Pending |

> [!CAUTION]
> Items marked pending have not yet been recorded as tested against the latest merged application.

---

## 🚀 Milestone 4: Automation, supplier portal, security and Docker

When a requisition gets its **final approval**, the system now **chooses the best supplier, creates the purchase order, sends it and emails the supplier** by itself. Suppliers move the order forward in **their own portal**, and the procurement team follows every order on a **live dashboard**. Sign-in uses **JWT with an email OTP**, and the whole stack starts with **one Docker command**.

### ✨ Main features

| Feature | Owner | What it does |
|---|---|---|
| Automatic PO generation | Surya | Final approval → PO at catalog prices + 18% GST, status Sent, stock reserved |
| Automatic supplier selection | Shahiti | Only suppliers with stock; score = 40% price + 30% rating + 20% on-time + 10% delivery time |
| Supplier notification | Amar | Email (Mailpit in the demo) + portal notice when a PO is sent |
| Supplier portal | Teja | My orders: Accept → Processing → Dispatch (tracking no.) → Partial / full delivery; My catalog |
| Live dashboard | Amar | Open POs, delivery progress, Late badge; refreshes every 15 s |
| Selection panel and catalog UI | Shahiti | "Why this supplier" score panel, Auto badge, catalog tab |
| JWT sign-in, email OTP, forgot password | Surya (backend), Teja (frontend) | 6-digit code, 5-min expiry, 5 tries, 30 s resend |
| Role-based API security | Shahiti | `@PreAuthorize` on every controller; suppliers see only their own orders |
| Docker deployment | Surya | MySQL + Mailpit + backend + frontend with `docker compose up -d --build` |
| Postman M4, tests, docs | Surya | 68-request end-to-end collection, live-orders tests, user guide, API docs, summary |

### 🎭 Demo logins (fake data, password `Demo@123`)

| Person | Email | Role |
|---|---|---|
| Rahul Sharma | `rahul.sharma@demo.local` | Employee |
| Anita Rao | `anita.rao@demo.local` | Manager |
| Vikram Das | `vikram.das@demo.local` | Procurement officer |
| Neha Gupta | `neha.gupta@demo.local` | Finance |
| System Admin | `admin@demo.local` | Admin |
| Karan Mehta | `karan.mehta@demo.local` | Manager (HR) |
| Priya Nair | `priya.nair@demo.local` | Employee (HR) |
| Apex IT (supplier) | `sales@apexit.demo.local` | Supplier |
| Kalinga Office Mart (supplier) | `orders@kalingaoffice.demo.local` | Supplier |
| Zenith Electronics (supplier) | `sales@zenith.demo.local` | Supplier |

The sign-in code arrives in **Mailpit** at <http://localhost:8025>.

### 🐳 Run everything with Docker

```bash
cp .env.example .env      # then set your own local values in .env
docker compose up -d --build
```

| Service | Address |
|---|---|
| Frontend | <http://localhost:3000> |
| Backend / Swagger | <http://localhost:8080/swagger-ui.html> |
| Mailpit (demo inbox) | <http://localhost:8025> |

> [!IMPORTANT]
> `.env` holds your local passwords and secret. It is git-ignored; never commit it.

### 📚 Milestone 4 documentation

- [Milestone 4 summary](docs/milestone4/milestone4-summary.md)
- [User guide](docs/milestone4/user-guide.md)
- [API reference](docs/milestone4/api.md)
- [Automation: approval → PO → supplier](docs/milestone4/automation.md)
- [Supplier portal](docs/milestone4/supplier-portal.md)
- [Security](docs/milestone4/security.md)
- [Frontend sign-in](docs/milestone4/frontend-auth.md)
- [Deployment with Docker](docs/milestone4/deployment.md)
- [Milestone 4 Postman collection](postman/m4/README.md)

### ➕ Added in the final phase

| Feature | What it does |
|---|---|
| Complaint box | Staff and suppliers raise complaints; the category routes them to Procurement, Finance or Admin |
| Supplier approval by Admin | Procurement registers a supplier; only Admin approves it. On approval the supplier gets a portal login and a welcome email |
| Roles & access | A page in the app that shows what each role can do |
| Supplier exit | A supplier asks to end the partnership; Admin approves when no orders are open |
| Invoices and payments | Supplier invoices after delivery; Finance checks it against the PO and the goods kept, approves and records the payment. Delivery and payment receipts for everyone |
| Deadlines, reminders, escalation, delegation | 48 h per approval level (72 h for Finance), reminder at 75%, escalation to Admin; an approver on leave can delegate |
| Supplier selection details | "Why this supplier" score panel; suppliers without enough stock are skipped |
| Quotations (RFQ) | When no catalog supplier fits, Procurement asks suppliers for sealed quotes and orders from the best one |
| Inspection and returns | Reject damaged or wrong goods. The supplier issues a credit note, or sends a replacement, which goes back into "still to deliver" (10 ordered, 5 received, 1 returned → 6) |
| Supplier can reject an order | A supplier rejects a sent PO with a reason; the order is cancelled, stock released, and the next best supplier is chosen automatically |
| Chat on every order | Procurement and the supplier talk inside the PO |
| Journey timeline and scorecards | Every request shows each step with who and when; suppliers get a performance scorecard |
| Admin users screen | Admin adds users, sets roles and activates or deactivates accounts |

Full details: [`mentor-additions.md`](docs/milestone4/mentor-additions.md) and the [user guide](docs/milestone4/user-guide.md).

### 🔍 Verification status

| Item | Status |
|---|:---:|
| Postman M4 end-to-end (OTP sign-in → approvals → auto PO → supplier portal → live dashboard → security → password reset) | 🟢 **107/107 passed** → [run summary](postman/results/m4-run-summary.png) |
| Live-orders API tests | 🟢 7/7 passed |
| Automatic PO in the browser (PO sent, supplier email in Mailpit, visible in the portal) | 🟢 Checked |
| Full JUnit run, browser click-through and fresh Docker run after the final merge | 🟢 Done (31 Dec 2026, after PR #80) |
| Supplier reject and replacement returns (`ReplacementAndRejectTest`, 6 tests) | 🟢 Passed |

---

## 👏 Contributors

**Team:** Surya (team lead) · Shahiti · Teja · Amar

See the milestone documentation and repository history for module ownership.