# Purchase Request Module (Weekend Assignment)

The first working module of the Enterprise Procurement System. Employees can create, view, update and change the status of purchase requests through REST APIs.

**Tech:** Java 17 · Spring Boot 3.5 · Spring Data JPA (Hibernate) · MySQL 8.4 · Bean Validation · Postman

---

## 1. Layered architecture

```
Postman / client
      │  JSON over HTTP
      ▼
PurchaseRequestController   (controller)  receives requests, validates the body with @Valid
      │
      ▼
PurchaseRequestService      (service)     business rules: PENDING-only edits, allowed statuses, ID must exist
      │
      ▼
PurchaseRequestRepository   (repository)  Spring Data JPA: save, findAll, findById
      │  Hibernate generates the SQL
      ▼
MySQL table: purchase_requests
```

| Package | Files |
|---|---|
| `entity` | `PurchaseRequest`, `RequestStatus` |
| `dto` | `PurchaseRequestDto` (input + validation), `StatusUpdateDto`, `PurchaseRequestResponse` (output), `ApiResponse` (success wrapper) |
| `repository` | `PurchaseRequestRepository` |
| `service` | `PurchaseRequestService` |
| `controller` | `PurchaseRequestController` |
| `exception` | `GlobalExceptionHandler`, `ResourceNotFoundException`, `InvalidRequestStateException`, `InvalidStatusException` |

None of the business logic is in the controller. It follows Controller → Service → Repository.

---

## 2. Entity and table

| Attribute (Java) | Column (MySQL) | Java type | Notes |
|---|---|---|---|
| requestId | request_id | `Long` | `@Id @GeneratedValue(IDENTITY)`, MySQL AUTO_INCREMENT |
| requesterName | requester_name | `String` | VARCHAR(100) |
| department | department | `String` | VARCHAR(50) |
| itemName | item_name | `String` | VARCHAR(150) |
| category | category | `String` | VARCHAR(100) |
| quantity | quantity | `Integer` | CHECK > 0 |
| estimatedPrice | estimated_price | `BigDecimal` | DECIMAL(15,2), price **per item**, CHECK > 0 |
| justification | justification | `String` | VARCHAR(500) |
| status | status | `RequestStatus` enum | `@Enumerated(STRING)`, defaults to **PENDING** |
| createdAt | created_at | `LocalDateTime` | set by `@PrePersist`, never changes |
| updatedAt | updated_at | `LocalDateTime` | set by `@PrePersist`, refreshed by `@PreUpdate` |

The response also includes **totalEstimatedCost** = quantity × estimatedPrice. It's calculated, not stored.

The table is created by `src/main/resources/schema.sql`. Hibernate only maps it (`ddl-auto=none`).

---

## 3. REST APIs

Base URL: `http://localhost:8080/api/purchase-requests`

| # | Method | URL | Purpose | Success |
|---|---|---|---|---|
| 1 | POST | `/api/purchase-requests` | Create a request (status = PENDING, ID generated) | 201 Created |
| 2 | GET | `/api/purchase-requests` | Get all requests | 200 OK |
| 3 | GET | `/api/purchase-requests/{id}` | Get one request | 200 OK |
| 4 | PUT | `/api/purchase-requests/{id}` | Update details (PENDING only) | 200 OK |
| 5 | PATCH | `/api/purchase-requests/{id}/status` | Change status to APPROVED / REJECTED / CANCELLED (PENDING only) | 200 OK |

### Example: create (API 1)
Request body:
```json
{
  "requesterName": "Rahul",
  "department": "IT",
  "itemName": "Laptop",
  "category": "IT Equipment",
  "quantity": 5,
  "estimatedPrice": 50000,
  "justification": "Required for new project team members."
}
```
Response `201 Created`:
```json
{
  "success": true,
  "message": "Purchase request created successfully",
  "data": {
    "requestId": 1,
    "requesterName": "Rahul",
    "department": "IT",
    "itemName": "Laptop",
    "category": "IT Equipment",
    "quantity": 5,
    "estimatedPrice": 50000,
    "totalEstimatedCost": 250000,
    "justification": "Required for new project team members.",
    "status": "PENDING",
    "createdAt": "2026-11-16T20:15:30.123",
    "updatedAt": "2026-11-16T20:15:30.123"
  },
  "timestamp": "2026-11-16T20:15:30.130"
}
```

### Example: change status (API 5)
```json
{ "status": "APPROVED" }
```
This is case-insensitive, so `"approved"` also works.

---

## 4. Business validations

| # | Rule | Where it's checked | Error |
|---|---|---|---|
| 1 | Requester name cannot be empty | `@NotBlank` in `PurchaseRequestDto` | 400 *"Requester name cannot be empty"* |
| 2 | Department cannot be empty | `@NotBlank` | 400 *"Department cannot be empty"* |
| 3 | Item name cannot be empty | `@NotBlank` | 400 *"Item name cannot be empty"* |
| 4 | Quantity must be greater than zero | `@Positive` (+ DB CHECK) | 400 *"Quantity must be greater than zero"* |
| 5 | Estimated price must be greater than zero | `@Positive` (+ DB CHECK) | 400 *"Estimated price must be greater than zero"* |
| 6 | Justification cannot be empty | `@NotBlank` | 400 *"Justification cannot be empty"* |
| 7 | Request ID must exist before updating | `findExisting()` in service | 404 *"Purchase request with ID 99 does not exist"* |
| 8 | Only PENDING requests can be edited or have their status changed | `ensurePending()` in service | 409 *"…cannot be updated because its status is APPROVED. Only PENDING requests can be modified."* |
| + | Status must be APPROVED, REJECTED or CANCELLED | `parseStatus()` in service | 400 *"Invalid status 'DONE'. Allowed values: APPROVED, REJECTED, CANCELLED"* |
| + | Category cannot be empty | `@NotBlank` | 400 |
| + | Wrong JSON type (e.g. `"quantity": "five"`) | `GlobalExceptionHandler` | 400 |
| + | Non-numeric ID (e.g. `/abc`) | `GlobalExceptionHandler` | 400 |

Error format:
```json
{
  "success": false,
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "details": {
    "quantity": "Quantity must be greater than zero",
    "estimatedPrice": "Estimated price must be greater than zero"
  },
  "timestamp": "2026-11-16T20:20:01.456"
}
```

---

## 5. Testing with Postman

Collection file: `postman/Purchase-Request-Module.postman_collection.json` (17 requests with automatic tests).

| Folder | Scenarios |
|---|---|
| 1. Happy path | Create → Get all → Get by ID → Update → Approve |
| 2. Business rule checks | Edit an approved request (409) · Change an approved request's status (409) · Get or update ID 99999 (404) · Invalid status "DONE" (400) · Status back to PENDING (400) · Cancel a request (200) |
| 3. Validation checks | All fields invalid (400 with every message) · Missing fields · Quantity as text · Non-numeric ID |

To run it: Postman → **Import** → choose the file → right-click the collection → **Run collection** → **Run**. Every test should pass.

Verify in MySQL Workbench:
```sql
SELECT * FROM procurement_db.purchase_requests;
```
