# Approval Engine — Milestone 2

**Owner:** Surya · **Module:** 2 – Workflow Automation Engine · **Code:** `service/ApprovalEngineService.java`
**Tests:** `ApprovalEngineServiceTest.java` (8 tests, all passing) · **Merged in:** PR #9

## 1. What it does

The approval engine moves every purchase requisition through a **multi-level approval chain**
decided by configurable rules in the `approval_rules` table — not hard-coded in Java.

| Level | Approver | Needed when | SLA (time to act) |
|---|---|---|---|
| L1 | Manager (the requester's own manager) | Every requisition | 48 hours |
| L2 | Procurement Officer | Every requisition | 48 hours |
| L3 | Finance | Total ≥ ₹1,00,000 **or** the department budget is short | 72 hours |

Changing a limit (for example Finance from ₹1,00,000 to ₹2,00,000) only needs a change in
`approval_rules` — no code change.

## 2. How a requisition moves

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> PENDING_MANAGER: submit
    PENDING_MANAGER --> PENDING_PROCUREMENT: L1 approves
    PENDING_PROCUREMENT --> PENDING_FINANCE: L2 approves (L3 needed)
    PENDING_PROCUREMENT --> APPROVED: L2 approves (L3 not needed)
    PENDING_FINANCE --> APPROVED: L3 approves
    PENDING_MANAGER --> REJECTED: reject
    PENDING_PROCUREMENT --> REJECTED: reject
    PENDING_FINANCE --> REJECTED: reject
    PENDING_MANAGER --> RETURNED: return
    PENDING_PROCUREMENT --> RETURNED: return
    PENDING_FINANCE --> RETURNED: return
    RETURNED --> PENDING_MANAGER: edit and resubmit
    APPROVED --> [*]
    REJECTED --> [*]
```

## 3. The three operations

### 3.1 `startApproval(requisition)` — called when the requester submits
1. Deletes any old steps (a RETURNED requisition being resubmitted starts fresh).
2. Checks the department budget: **budget short** = total > allocated − committed − consumed.
3. For each active rule (L1, L2, L3) creates one row in `approval_steps`:
   - first needed level → **PENDING**, with `due_at` = now + SLA hours
   - later needed levels → **WAITING**
   - levels not needed → **SKIPPED** (kept so the history is complete)
4. L1 is assigned to the requester's manager (`users.manager_id`).
5. Sets the requisition to `PENDING_MANAGER`, level 1, and notifies the approver.

Example — Rahul (IT) submits **₹40,000**: `L1 PENDING (Anita) · L2 WAITING · L3 SKIPPED`
Example — Rahul submits **₹2,50,000**: `L1 PENDING (Anita) · L2 WAITING · L3 WAITING`

### 3.2 `approve(stepId, userId, comments)`
- Marks the step **APPROVED** (who, when, optional comment).
- Next WAITING level becomes **PENDING** with a new deadline; the requisition status follows
  (`PENDING_PROCUREMENT`, then `PENDING_FINANCE`).
- No level left → requisition **APPROVED**, `closed_at` set, and the amount is added to the
  department budget's `committed_amount`.

### 3.3 `reject(...)` and `returnForChanges(...)`
- **Comments are required.**
- The step becomes REJECTED / RETURNED; remaining WAITING levels become SKIPPED.
- **Rejected** is final. **Returned** goes back to the requester, who can edit and submit again.

## 4. Who may act (checked on every decision)

| Rule | Result if broken |
|---|---|
| The requester cannot approve their own requisition | 403 Forbidden |
| The user must have the step's role (MANAGER / PROCUREMENT_OFFICER / FINANCE) | 403 Forbidden |
| If the step is assigned to a person (L1 → the manager), only that person | 403 Forbidden |
| The step must exist | 404 Not Found |
| The step must be PENDING (cannot approve twice) | 409 Conflict |
| Comment missing on reject / return | 400 Bad Request |

Until JWT login (Milestone 4), the acting user comes from the `X-User-Id` request header.

## 5. Audit trail and notifications

Every action is recorded through `AuditLogService` (APPROVAL_STARTED, APPROVE_L1…L3, APPROVED,
REJECTED_Ln, RETURNED_Ln) and the right people are informed through `NotificationService`:
the next approver when a level becomes PENDING, and the requester when the requisition is
approved, rejected or returned.

## 6. Tests

| Test | Proves |
|---|---|
| smallRequisitionNeedsManagerAndProcurementOnly | ₹40,000 → L1 + L2, Finance skipped, L1 assigned to the manager |
| bigRequisitionGoesThroughAllThreeLevelsAndCommitsBudget | ₹2,50,000 → three approvals → APPROVED, budget reduced by ₹2,50,000 |
| financeIsRequiredWhenBudgetIsShortEvenBelowOneLakh | ₹60,000 with only ₹50,000 left → Finance required |
| requesterCannotApproveOwnRequisition | Self-approval → 403 |
| onlyTheAssignedManagerCanApproveLevelOne | Another manager → 403 |
| wrongRoleCannotApprove | Finance acting on the Procurement level → 403 |
| rejectNeedsCommentsAndClosesTheRequisition | Blank comment → 400; reject → REJECTED, rest SKIPPED; act again → 409 |
| returnedRequisitionCanBeSubmittedAgainWithFreshSteps | Return → resubmit → fresh steps from L1 |

Run them in IntelliJ: right-click `src/test/java` → **Run 'All Tests'**.

## 7. Planned next

- **Escalation:** a scheduled job that marks overdue PENDING steps as ESCALATED and notifies
  the next person (the `due_at` and `escalated_to` columns are already in place).
- **APIs:** approver queue, approve / reject / return and approval history endpoints
  (`ApprovalController`, Vedant).