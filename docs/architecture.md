# System Architecture – Enterprise Procurement System

## 1. Overview
The Enterprise Procurement System centralises purchasing for an organisation. Employees raise purchase requisitions, which go through a multi-level approval workflow (Manager → Procurement → Finance). Approved requisitions become purchase orders sent to verified suppliers, and every action is tracked for analytics and audit.

The system is built as a layered Spring Boot application with a MySQL database. Each layer has one clear responsibility, which makes it easier to build, test and secure.

## 2. Architecture diagram
![Architecture](architecture-diagram.png

## 3. Layers

| Layer | Technology | Responsibility |
|---|---|---|
| **Frontend** | React, HTML5, CSS3, JavaScript | Screens for requisitions, approvals, suppliers, purchase orders and dashboards. Talks to the backend only through REST APIs. |
| **Security** | Spring Security, JWT | Every request passes through here first. Validates the JWT token, applies role-based access (e.g. only Finance gives final approval on high-value requests) and records important actions in the audit log. |
| **API** | Spring Web MVC, Swagger / OpenAPI | REST controllers receive requests, validate input and return JSON. Errors are handled in one place (`GlobalExceptionHandler`) so every error has the same format. |
| **Service** | Spring Boot services | Business logic: supplier master data, approval workflow, purchase order management and analytics. Also notifications, SLA escalation and PDF/Excel export. |
| **Data Access** | Spring Data JPA, Hibernate | Repositories read and write the database using Java objects instead of hand-written SQL. Transactions keep the data consistent. |
| **Database** | MySQL 8.4 | `procurement_db` with 18 tables: users and departments, suppliers, requisitions and approvals, purchase orders, audit logs and notifications. |

**External systems:** approved purchase orders can be sent to an ERP / finance system over REST, and an email server (SMTP) sends approval and delay alerts.

## 4. Request flow
1. The user acts in the browser (e.g. submits a requisition).
2. The frontend sends a REST request (JSON) with a JWT token.
3. **Security** checks the token and the user's role.
4. The **Controller** validates the input and calls the service.
5. The **Service** applies the business rules (e.g. which approval level is next).
6. The **Repository** saves or reads data through Hibernate.
7. **MySQL** stores the data.
8. The result returns the same way as a JSON response.

## 5. Project package structure

```
com.vidzai.procurement
├── config/       Swagger / OpenAPI configuration
├── controller/   REST endpoints
├── service/      Business logic
├── repository/   Spring Data JPA repositories
├── entity/       Hibernate entities (mapped to schema.sql tables)
├── dto/          Request / response objects
└── exception/    Global error handling
```

## 6. Technology choices

| Technology | Why we chose it |
|---|---|
| **Java 17** | Long-term-support version, stable, and required by Spring Boot 3. |
| **Spring Boot 3.5** | Fast setup with auto-configuration, embedded server, and a large ecosystem (security, data, validation). |
| **Spring Data JPA / Hibernate** | Maps Java classes to tables, removes repetitive SQL, and manages transactions. |
| **MySQL 8.4** | Procurement data is relational (suppliers, requisitions, orders are linked) and needs ACID transactions. Free and widely used. |
| **JWT + Spring Security** | Stateless authentication suits REST APIs; role-based access protects each endpoint. |
| **Swagger / OpenAPI** | Automatic, always up-to-date API documentation that can also be used for testing. |
| **Maven** | Manages dependencies and builds the project the same way on every laptop. |
| **Git / GitHub** | Version control with feature branches and pull requests so five members can work in parallel safely. |

## 7. Current status (Milestone 1)
- Development environment set up: Spring Boot + MySQL running, 18 tables created from `../src/main/resources/schema.sql`, Swagger UI available.
- Architecture diagram complete.
- Database design, workflow design, API specification and security plan are documented by the team in the `` folder.