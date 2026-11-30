# Requisition Workflow — Milestone 2

The requisition workflow implements the requester-facing part of Milestone 2. A
requisition is created as a draft, can be edited while it is a draft or returned,
and is submitted to `ApprovalEngineService` for approval routing. It is separate
from the simplified `/api/purchase-requests` assignment module.

## Endpoints

All routes are under `/api/requisitions` and require `X-User-Id` to identify the
acting user until JWT authentication is implemented.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/requisitions` | Create a DRAFT requisition; returns 201 |
| GET | `/api/requisitions?status=` | List requests visible to the caller; optional status filter |
| GET | `/api/requisitions/{id}` | Return one visible requisition |
| PUT | `/api/requisitions/{id}` | Replace draft/returned requisition details and items |
| POST | `/api/requisitions/{id}/submit` | Validate preferred suppliers and start approval |
| POST | `/api/requisitions/{id}/cancel` | Cancel a draft, returned, or not-yet-actioned manager-level request |

## Rules

- The requester and department come from the identified user; clients cannot
  assign a requisition to another requester.
- The server calculates each line total and the requisition total using
  `BigDecimal`. A new requisition starts in DRAFT with MEDIUM priority by default.
- Requesters may edit only their own DRAFT or RETURNED requisitions. Editing
  replaces the line items and recalculates totals.
- Submission is allowed only for the requester on a DRAFT or RETURNED requisition.
  Preferred suppliers, when provided, must be ACTIVE. The service records
  `submittedAt` and delegates approval-level selection to
  `ApprovalEngineService.startApproval`.
- Cancellation is allowed for DRAFT and RETURNED requisitions, and while the
  manager-level step is still pending. Any pending or waiting approval steps are
  marked SKIPPED.
- Employees see their own requisitions, managers see their department, and
  Procurement, Finance, and Admin roles can see all. Unauthorized detail access
  and edits return 403; missing requisitions return 404.
- Create, update, submit, and cancel actions are recorded by `AuditLogService`.

## Verification

`RequisitionServiceTest` covers calculated totals, submission into the approval
engine, edit/submit ownership, status restrictions, cancellation, resubmission
after return, and the active-supplier rule. `RequisitionControllerTest` covers
HTTP creation and nested DTO validation. The Postman collection at
`postman/m2/requisitions.postman_collection.json` covers the guided create,
validation, ownership, submit, edit-after-submit, and cancellation scenarios.
Run the JUnit tests with:

```text
mvn -Dtest=RequisitionServiceTest test
```

The test profile uses the in-memory H2 database. The current acting-user header is
for development only; it is not a substitute for authentication.
