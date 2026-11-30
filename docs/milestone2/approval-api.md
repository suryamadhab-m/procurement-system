# Approval APIs — Milestone 2

**Owner:** Vedant (assigned) · **Built by:** Surya (covering) · **Module:** 2 – Workflow Automation Engine
**Merged in:** PR #13 (code) and PR #14 (API docs)
**Code:** `ApprovalController`, `ApprovalService`, `DecisionRequest`, `PendingApprovalResponse`, `ApprovalStepResponse`
**Tests:** `ApprovalControllerTest` (5 HTTP tests)

## 1. What it does

These are the endpoints approvers use. The rules themselves live in the approval engine
(see [approval-engine.md](approval-engine.md)); this layer exposes them over REST, shows each approver
their own queue, and returns the full approval history of a requisition.

## 2. Endpoints

| Method | Path | Body | Success |
|---|---|---|---|
| GET | `/api/approvals/pending` | — | 200 – my queue, oldest deadline first |
| POST | `/api/approvals/{stepId}/approve` | `{ "comments": "..." }` (optional, body can be left out) | 200 |
| POST | `/api/approvals/{stepId}/reject` | `{ "comments": "..." }` (required) | 200 |
| POST | `/api/approvals/{stepId}/return` | `{ "comments": "..." }` (required) | 200 |
| GET | `/api/requisitions/{id}/approval-history` | — | 200 – L1, L2, L3 with who acted, when and comments |

All approval endpoints use the `X-User-Id` header to identify the approver.

## 3. Who sees what in the queue

`GET /api/approvals/pending` returns only PENDING steps where:
1. the user has the step's role (MANAGER / PROCUREMENT_OFFICER / FINANCE),
2. the step is assigned to that user, or to nobody, and
3. the requisition is **not** the user's own.

So Anita (IT manager) sees only the L1 steps of her own team; Vikram sees every L2 step; Neha sees every
L3 step; Rahul never sees his own requisition.

## 4. Example – approve level 1

`POST /api/approvals/1/approve` · header `X-User-Id: 1` (Anita) · body `{ "comments": "Approved for the new team" }`

```json
{
  "success": true,
  "message": "Level 1 approved. Requisition is now PENDING_PROCUREMENT",
  "data": {
    "stepId": 1,
    "prNumber": "PR-2026-00001",
    "approvalLevel": 1,
    "approverRole": "MANAGER",
    "status": "APPROVED",
    "actedByName": "Anita Rao",
    "comments": "Approved for the new team",
    "requisitionStatus": "PENDING_PROCUREMENT",
    "currentApprovalLevel": 2
  }
}
```

Every decision response includes the requisition's **new status**, so the caller knows what happens next
(`PENDING_PROCUREMENT`, `PENDING_FINANCE`, `APPROVED`, `REJECTED` or `RETURNED`).

## 5. Errors

| Situation | Code |
|---|---|
| `X-User-Id` header missing | 400 |
| Reject / return without comments | 400 |
| Approving your own requisition | 403 |
| Wrong role for this level | 403 |
| Step assigned to another manager | 403 |
| Unknown step, requisition or user | 404 |
| Step already decided (not PENDING) | 409 |

## 6. Tests – `ApprovalControllerTest`

These call the real endpoints over HTTP (MockMvc) as different users.

| Test | Proves |
|---|---|
| fullChainManagerProcurementFinanceThroughTheApi | ₹2,50,000 requisition: Anita → Vikram → Neha approve via the API → APPROVED; history shows 3 levels with names |
| queueShowsOnlyStepsTheUserCanActOn | Karan and Rahul do not see Anita's step in their queues |
| rejectNeedsCommentsThenClosesTheRequisition | No comment → 400; reject → REJECTED; acting again → 409 |
| returnSendsItBackToTheRequester | Return → RETURNED |
| forbiddenAndMissingHeaderCases | Self-approval 403, wrong manager 403, no header 400, unknown requisition 404 |

## 7. Documentation

- `docs/api-spec.md` section 4 – implementation status, real request/response examples, error messages
- `docs/openapi-m2.yaml` – live OpenAPI 3 contract exported from the running application
- Swagger UI – `http://localhost:8080/swagger-ui.html`, section **Approvals**