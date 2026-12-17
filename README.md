# 🏢 Enterprise Procurement System

**Infosys Springboard Internship – Vidzai Digital**

![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![Hibernate](https://img.shields.io/badge/Hibernate-Spring%20Data%20JPA-59666C?logo=hibernate&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)
![OpenAPI](https://img.shields.io/badge/Swagger-OpenAPI-85EA2D?logo=swagger&logoColor=black)
![React](https://img.shields.io/badge/React-Vite-61DAFB?logo=react&logoColor=black)

> **Stack:** Java 17 · Spring Boot 3.5 · Hibernate / Spring Data JPA · MySQL 8 · Swagger/OpenAPI · React · Vite

---

## 🚦 Project Status

| Milestone | Status | Scope |
|---|:---:|---|
| **Milestone 1** | ✅ Done | Foundation, schema, Purchase Request module |
| **Milestone 2** | ✅ Done | Suppliers, requisitions, 3-level approval workflow, users / audit / notifications |
| **Milestone 3** | ✅ Done | Purchase orders, reporting, React frontend and integration |

### 📚 Quick links

- ➡️ **Milestone 2 summary:** [`milestone2-summary.md`](docs/milestone2/milestone2-summary.md)
- ➡️ **Milestone 3 summary:** [`milestone3-summary.md`](docs/milestone3/milestone3-summary.md)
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
8. [Database at a glance](#-database-at-a-glance-19-tables)
9. [Milestone 2: Procurement workflow](#-milestone-2-procurement-workflow)
10. [Milestone 3: Purchase orders, reporting and React frontend](#-milestone-3-purchase-orders-reporting-and-react-frontend)
11. [Contributors](#-contributors)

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

- `schema.sql` creates all **19 tables**.
- `data.sql` loads roles, departments, categories, approval rules and budgets.

Then open:

| URL | What you should see |
|---|---|
| <http://localhost:8080/api/system/status> | `"schemaReady": true`, `"tablesPresent": "19/19"` |
| <http://localhost:8080/swagger-ui.html> | Swagger UI with the available APIs |
| <http://localhost:8080/api/master/departments> | 5 departments read through Hibernate |
| <http://localhost:8080/actuator/health> | `"status": "UP"` |

In MySQL Workbench, `procurement_db` will show all 19 tables. To get an ER diagram for your documentation, use **Database → Reverse Engineer**.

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

> [!WARNING]
> The project brief is marked confidential, so make the repository **private**.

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
├── schema.sql     19-table MySQL schema (single source of truth)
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

## 🗄️ Database at a glance (19 tables)

| Group | Tables |
|---|---|
| 👥 Users & organisation | `roles`, `departments`, `users`, `user_roles` |
| 🏭 Module 1 – Master data | `categories`, `suppliers`, `supplier_categories` |
| ✅ Module 2 – Workflow | `approval_rules`, `budgets`, `purchase_requisitions`, `requisition_items`, `approval_steps` |
| 📦 Module 3 – Purchase orders | `purchase_orders`, `po_items`, `po_status_history`, `supplier_performance` |
| 🔔 Module 5 – Audit & alerts | `audit_logs`, `notifications` |
| 📝 Purchase Request module (built) | `purchase_requests` |

> [!NOTE]
> **Seeded approval chain:** Manager (all) → Procurement review (all) → Finance (≥ ₹1,00,000). You can change it in `approval_rules` without touching code.

---

## 🔄 Milestone 2: Procurement workflow

| Module | Owner | Base path | Guide |
|---|---|---|---|
| Supplier management | Shahiti | `/api/suppliers`, `/api/categories` | [`supplier-management.md`](docs/milestone2/supplier-management.md) |
| Requisition workflow | Tejas | `/api/requisitions` | [`requisition-workflow.md`](docs/milestone2/requisition-workflow.md) |
| Approval engine and APIs | Surya | `/api/approvals`, `/api/requisitions/{id}/approval-history` | [`approval-engine.md`](docs/milestone2/approval-engine.md), [`approval-api.md`](docs/milestone2/approval-api.md) |
| Users, audit log, notifications | Amar | `/api/users`, `/api/admin/users`, `/api/audit-logs`, `/api/notifications` | [`users-audit-notifications.md`](docs/milestone2/users-audit-notifications.md) |

> [!IMPORTANT]
> **Who is acting:** Milestone 2 APIs read the acting user from the `X-User-Id` request header (JWT login replaces it in Milestone 4). A missing header returns `400`.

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
| Dashboard and reports | Tejas | Spend, budget, supplier and purchase-order reporting |
| Requisitions and approvals UI | Amar | Requisition list, creation, detail, approval queue and approval decisions |
| Notifications and audit UI | Amar | Notification bell, unread count, mark-as-read and audit-log search |
| API documentation | Amar | API specification and OpenAPI export |
| Postman collection | Tejas | End-to-end Milestone 3 collection in `postman/m3/` |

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
> The frontend uses the backend API and the `X-User-Id` header to identify the selected demo user during this milestone. Keep both backend and frontend running while testing.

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
| Reject / Return decisions and audit-log authorization | ⏳ Pending |
| Report export (PDF / XLSX) and supplier-performance report | ⏳ Pending |
| Full UI quality checklist (console, 1366×768, mockup match) | ⏳ Pending |

> [!CAUTION]
> Items marked pending have not yet been recorded as tested against the latest merged application.

---

## 👏 Contributors

See the milestone documentation and repository history for module ownership and implementation contributions.