# Enterprise Procurement System

Infosys Springboard Internship – Vidzai Digital
Java 17 · Spring Boot 3.5 · Hibernate / Spring Data JPA · MySQL 8 · Swagger/OpenAPI

**Status:** Milestone 1 ✓ (foundation, schema, Purchase Request module) · **Milestone 2 ✓ (suppliers, requisitions, 3-level approval workflow, users/audit/notifications)**

➡ Milestone 2 summary: [`docs/milestone2/milestone2-summary.md`](docs/milestone2/milestone2-summary.md)
➡ Purchase Request APIs (Milestone 1 task): [`docs/purchase-request-module.md`](docs/purchase-request-module.md)

---

## 1. Install these (one time)

| Tool | Version | Notes |
|---|---|---|
| JDK | 17 (Eclipse Temurin) | https://adoptium.net. Tick "Set JAVA_HOME" in the installer |
| IntelliJ IDEA | Community edition | Comes with Maven built in |
| MySQL | 8.0 Community | In the MySQL Installer, choose **Server + Workbench**. Remember the root password |
| Git | latest | |
| Postman | optional | Swagger UI already lets you test the APIs |

To check, open a new terminal and run `java -version`. It should print 17.x.

## 2. Open the project

1. Unzip the project, then in IntelliJ go to **File → Open** and select the `procurement-system` folder.
2. Wait for Maven to download the dependencies (bottom-right progress bar, first time only).
3. If IntelliJ asks, set **Project SDK = 17** and **Enable annotation processing** (needed by Lombok).

## 3. Point it at your MySQL

Open `src/main/resources/application.properties` and change the password on this line to your MySQL root password:

```
spring.datasource.password=${DB_PASSWORD:root}
```

(Or leave the file alone and set an environment variable `DB_PASSWORD`.)
You do **not** need to create the database. `createDatabaseIfNotExist=true` creates `procurement_db` on first run.

## 4. Run it

Right-click `ProcurementApplication.java` and choose **Run**. On startup:
- `schema.sql` creates all 19 tables
- `data.sql` loads roles, departments, categories, approval rules and budgets

Then open:

| URL | What you should see |
|---|---|
| http://localhost:8080/api/system/status | `"schemaReady": true`, `"tablesPresent": "19/19"` |
| http://localhost:8080/swagger-ui.html | Swagger UI with every API, including the Milestone 2 modules |
| http://localhost:8080/api/master/departments | 5 departments read through Hibernate |
| http://localhost:8080/actuator/health | `"status": "UP"` |

In MySQL Workbench, `procurement_db` will show all 19 tables. To get an ER diagram for your documentation, use **Database → Reverse Engineer**.

### No MySQL yet?
Run with the in-memory H2 database instead:
```
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```
In IntelliJ you can instead set *Active profiles* = `h2` in the run configuration. H2 console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:procurement_db`, user `sa`).

### Tests
```
mvn test
```
35 JUnit tests (H2 in-memory, MockMvc) check the schema, the approval engine, the approval and requisition APIs, users, audit and notifications.

## 5. Push to GitHub

The project brief is marked **confidential**, so make the repository **private**.
```
git init
git add .
git commit -m "Milestone 1: project setup and procurement database schema"
git branch -M main
git remote add origin https://github.com/<your-username>/procurement-system.git
git push -u origin main
```

## Troubleshooting

| Error | Fix |
|---|---|
| `Access denied for user 'root'` | Wrong password in `application.properties` |
| `Communications link failure` | MySQL service not running. Start **MySQL80** in Windows Services |
| `Port 8080 was already in use` | Change `server.port` in `application.properties` |
| Lombok getters "cannot find symbol" | IntelliJ → Settings → Build → Compiler → Annotation Processors → Enable |

---

## Project structure

```
src/main/java/com/vidzai/procurement
├── config/        OpenAPI (Swagger) configuration
├── controller/    REST endpoints
├── service/       Business logic
├── repository/    Spring Data JPA repositories
├── entity/        Hibernate entities (mapped to schema.sql tables)
├── dto/           Request/response objects (from Milestone 2)
└── exception/     Global JSON error handling
src/main/resources
├── schema.sql     19-table MySQL schema (single source of truth)
├── data.sql       Master/seed data
└── application.properties
```

## Database at a glance (19 tables)

| Group | Tables |
|---|---|
| Users & organisation | roles, departments, users, user_roles |
| Module 1 – Master data | categories, suppliers, supplier_categories |
| Module 2 – Workflow | approval_rules, budgets, purchase_requisitions, requisition_items, approval_steps |
| Module 3 – Purchase orders | purchase_orders, po_items, po_status_history, supplier_performance |
| Module 5 – Audit & alerts | audit_logs, notifications |
| Purchase Request module (built) | purchase_requests |

Seeded approval chain: **Manager (all) → Procurement review (all) → Finance (≥ ₹1,00,000)**. You can change it in `approval_rules` without touching code.

---

## Milestone 2: Procurement workflow

| Module | Owner | Base path | Guide |
|---|---|---|---|
| Supplier management | Shahiti | `/api/suppliers`, `/api/categories` | [supplier-management.md](docs/milestone2/supplier-management.md) |
| Requisition workflow | Tejas | `/api/requisitions` | [requisition-workflow.md](docs/milestone2/requisition-workflow.md) |
| Approval engine and APIs | Surya | `/api/approvals`, `/api/requisitions/{id}/approval-history` | [approval-engine.md](docs/milestone2/approval-engine.md), [approval-api.md](docs/milestone2/approval-api.md) |
| Users, audit log, notifications | Amar | `/api/users`, `/api/admin/users`, `/api/audit-logs`, `/api/notifications` | [users-audit-notifications.md](docs/milestone2/users-audit-notifications.md) |

**Who is acting:** Milestone 2 APIs read the acting user from the `X-User-Id` request header (JWT login replaces it in Milestone 4). A missing header returns 400.

**Demo users** (fake data from `data.sql`):

| ID | Name | Role |
|---|---|---|
| 1 | Anita Rao | Manager (Level 1) |
| 3 | Vikram Das | Procurement officer (Level 2) |
| 4 | Neha Gupta | Finance (Level 3) |
| 6 | Rahul Sharma | Employee |

**End-to-end test:** import [`postman/m2/Milestone-2-End-to-End.postman_collection.json`](postman/m2/Milestone-2-End-to-End.postman_collection.json) into Postman and run the whole collection with the app running. Expected: **122/122 passed** ([run summary](postman/results/m2-e2e-run-summary.png)).
