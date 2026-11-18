# Security & Integration Plan – Enterprise Procurement System

**Owner:** Amar (Role 5 – Security & integration design)

This document describes how users log in, how access is controlled, what is recorded in the audit log, and how the system connects to external systems. Security is implemented in **Milestone 4 (Weeks 7–8)**; this plan is the design for it.

Related documents: [`role-permission-matrix.md`](role-permission-matrix.md) (who can do what), [`api-spec.md`](api-spec.md) (endpoints), [`architecture.md`](architecture.md) (layers).

---

## 1. Authentication – login with JWT

### 1.1 Login flow

```mermaid
sequenceDiagram
    actor U as User
    participant F as Frontend
    participant A as Auth Controller
    participant S as Auth Service
    participant DB as MySQL (users, user_roles)

    U->>F: Enter email + password
    F->>A: POST /api/auth/login
    A->>S: authenticate(email, password)
    S->>DB: Find user by email
    DB-->>S: User + password_hash + roles
    S->>S: BCrypt.matches(password, password_hash)
    alt Password correct and user active
        S-->>A: Create JWT (userId, roles, expiry 1 hour)
        A-->>F: 200 OK + token
        F->>F: Store token in memory
    else Wrong password or inactive user
        A-->>F: 401 Unauthorized
    end
```

### 1.2 Using the token on every request

```mermaid
sequenceDiagram
    participant F as Frontend
    participant J as JWT Filter
    participant C as Controller
    participant SV as Service

    F->>J: Request + Authorization: Bearer <token>
    J->>J: Check signature and expiry
    alt Token valid
        J->>C: Request with user id and roles
        C->>C: @PreAuthorize role check
        C->>SV: Call service (ownership checks)
        SV-->>F: 200 / 201 response
    else Missing, invalid or expired token
        J-->>F: 401 Unauthorized
    end
```

### 1.3 Design decisions

| Item | Decision | Reason |
|---|---|---|
| Password storage | **BCrypt hash** in `users.password_hash`; never plain text | Even if the database leaks, passwords cannot be read |
| Token type | **JWT**, signed with HMAC-SHA256 | Stateless: the server stores no sessions, which suits REST APIs |
| Token contents | `sub` (user id), `email`, `roles`, `iat`, `exp` | Enough to check access without querying the database on every request |
| Token lifetime | **1 hour**; the user logs in again after expiry | Limits damage if a token is stolen |
| Secret key | Read from an **environment variable** (`JWT_SECRET`), not in code or GitHub | Same approach as `DB_PASSWORD` |
| Public endpoints | Only `POST /api/auth/login`, Swagger UI and `/actuator/health` | Everything else needs a valid token |
| Failed logins | Lock the account for 15 minutes after 5 failed attempts in a row | Protects against password guessing |

---

## 2. Authorisation – role-based access control (RBAC)

Access is checked in **two layers**:

| Layer | What is checked | How |
|---|---|---|
| **Endpoint (role)** | Does the user have a role that may call this API? | Spring Security `@PreAuthorize`, using the roles in the JWT |
| **Data (ownership)** | Is this user allowed to act on *this* record? | Checks in the service layer: own requisition, own department, assigned approver, no self-approval |

Examples:

```java
@PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','PROCUREMENT_OFFICER','FINANCE')")
@PostMapping("/api/requisitions")
public ResponseEntity<...> create(...) { ... }

@PreAuthorize("hasRole('PROCUREMENT_OFFICER')")
@PostMapping("/api/purchase-orders")
public ResponseEntity<...> createPurchaseOrder(...) { ... }

@PreAuthorize("hasRole('ADMIN')")
@PutMapping("/api/admin/approval-rules/{id}")
public ResponseEntity<...> updateRule(...) { ... }
```

### Error responses

| Situation | Status | Message (example) |
|---|---|---|
| No token, wrong token or expired token | **401 Unauthorized** | "Authentication required. Please log in." |
| Valid token, but the role is not allowed | **403 Forbidden** | "You do not have permission to perform this action." |
| Role allowed, but not the owner / not the assigned approver | **403 Forbidden** | "You can only approve requests from your own team." |

---

## 3. Audit logging

Every important action is written to the **`audit_logs`** table by the service layer, inside the same transaction as the change itself, so a change is never saved without its audit record.

| Action | entity_type | What is recorded |
|---|---|---|
| Create / update requisition | REQUISITION | who, when, old value, new value (JSON) |
| Submit / cancel requisition | REQUISITION | who, when, old status → new status |
| Approve / reject / return | APPROVAL_STEP | who, when, approval level, decision, comment |
| Supplier registered / verified / suspended | SUPPLIER | who, when, old and new status |
| Purchase order created / status changed | PURCHASE_ORDER | who, when, from status → to status |
| Approval rule or budget changed | APPROVAL_RULE / BUDGET | who, when, old value, new value |
| User created / role changed | USER | who, when, roles before and after |
| Login success / failure | USER | who (or email tried), when, IP address |

Rules:
- Audit records are **never updated or deleted** by the application.
- Only **ADMIN** can view audit logs.
- Passwords and tokens are **never** written to the log.

---

## 4. Integration plan

### 4.1 ERP / finance system

| Item | Design |
|---|---|
| What is sent | Approved purchase orders (PO number, supplier, items, amounts, department, budget code) |
| When | When a PO moves to **SENT** |
| How | REST call `POST {ERP_URL}/purchase-orders` with JSON |
| Security | API key in the request header, stored in an environment variable (`ERP_API_KEY`) |
| Response | ERP returns its own reference ID, stored with the PO |
| Failure | Retry 3 times; if it still fails, mark the PO as *sync pending* and notify Admin |
| Payment status | ERP calls back `POST /api/integrations/erp/payment-status` (API-key protected) when an invoice is paid |

### 4.2 Email notifications (SMTP)

Sent with Spring Mail through the company SMTP server. Every notification is also stored in the **`notifications`** table, so users see it in-app (`email_sent` records whether the email went out).

| Event | Sent to |
|---|---|
| Approval pending | The approver of the current level |
| Requisition approved / rejected / returned | The requester (with the approver's comment) |
| Approval overdue → escalated | The escalation contact and the original approver |
| PO created / sent | The requester; the supplier (PO details) |
| PO delivery delayed | The procurement officer and the requester |
| Budget nearly used (≥ 90 %) | Finance and the department manager |

### 4.3 System-to-system access

- External systems never use user logins. Each one gets its **own API key**, stored hashed, that can be revoked separately.
- Integration endpoints live under `/api/integrations/**` and accept **only API keys**, not user tokens.

---

## 5. General security practices

| Practice | How |
|---|---|
| No secrets in code or GitHub | `DB_PASSWORD`, `JWT_SECRET`, `ERP_API_KEY`, SMTP password come from environment variables |
| HTTPS | All traffic uses HTTPS in production |
| SQL injection protection | Only Spring Data JPA / prepared statements, never SQL built from strings |
| Input validation | Bean Validation on every DTO (`@NotBlank`, `@Positive` …), plus database CHECK constraints |
| Least privilege | Each role gets only the permissions in the role–permission matrix |
| Error messages | No stack traces or SQL errors shown to users; one consistent JSON error format |

---

## 6. Implementation plan (Milestone 4)

| Step | Work |
|---|---|
| 1 | Add `spring-boot-starter-security` and a JWT library to `pom.xml` |
| 2 | Create test users with BCrypt passwords and roles in `data.sql` |
| 3 | Build `POST /api/auth/login` and the JWT filter |
| 4 | Add `@PreAuthorize` to every controller method according to the matrix |
| 5 | Add ownership checks in the services and audit logging for each action |
| 6 | Add email notifications and the ERP integration endpoints |
| 7 | Test in Postman: every API with no token (401), wrong role (403) and correct role (200/201) |
