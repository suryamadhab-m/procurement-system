# Workflow Design – Enterprise Procurement System

**Owner:** Tejas (Role 3 – Workflow design)

This document describes how a purchase request moves through the system, from the moment an employee raises it until a purchase order is closed. It covers the requisition lifecycle, the purchase order lifecycle, the approval sequence and the routing rules.

The status values below are the same ones used in the database (`schema.sql`).

The diagrams are written in Mermaid, which GitHub draws automatically. The same diagrams are saved as images in [`diagrams/`](diagrams/) for slides and for viewers that don't support Mermaid.

---

## 1. Purchase requisition lifecycle

```mermaid
stateDiagram-v2
    [*] --> DRAFT : Employee creates requisition
    DRAFT --> SUBMITTED : Employee submits
    DRAFT --> CANCELLED : Requester cancels
    SUBMITTED --> PENDING_MANAGER : System creates approval steps
    SUBMITTED --> CANCELLED : Requester cancels
    PENDING_MANAGER --> PENDING_PROCUREMENT : Manager approves
    PENDING_MANAGER --> REJECTED : Manager rejects (comment required)
    PENDING_MANAGER --> RETURNED : Manager returns for changes
    PENDING_PROCUREMENT --> PENDING_FINANCE : Procurement approves, amount >= Rs 1,00,000
    PENDING_PROCUREMENT --> APPROVED : Procurement approves, amount < Rs 1,00,000
    PENDING_PROCUREMENT --> REJECTED : Procurement rejects
    PENDING_PROCUREMENT --> RETURNED : Procurement returns for changes
    PENDING_FINANCE --> APPROVED : Finance approves
    PENDING_FINANCE --> REJECTED : Finance rejects
    PENDING_FINANCE --> RETURNED : Finance returns for changes
    RETURNED --> DRAFT : Employee edits
    APPROVED --> CONVERTED_TO_PO : Procurement creates PO
    REJECTED --> [*]
    CANCELLED --> [*]
    CONVERTED_TO_PO --> [*]
```

| Status | Meaning | Who acts next |
|---|---|---|
| DRAFT | Being prepared; can still be edited | Employee |
| SUBMITTED | Sent for approval; approval steps are being created | System |
| PENDING_MANAGER | Waiting for level 1 approval | Reporting manager |
| PENDING_PROCUREMENT | Waiting for level 2 review | Procurement officer |
| PENDING_FINANCE | Waiting for level 3 approval (only for ≥ Rs 1,00,000) | Finance |
| RETURNED | Sent back with comments; goes back to DRAFT when edited | Employee |
| APPROVED | All required levels approved | Procurement officer (to create a PO) |
| REJECTED | Rejected at any level, with a mandatory comment. Final. | – |
| CANCELLED | Withdrawn by the requester before approval. Final. | – |
| CONVERTED_TO_PO | A purchase order has been created from it. Final. | – |

---

## 2. Purchase order lifecycle

```mermaid
stateDiagram-v2
    [*] --> CREATED : PO generated from approved requisition
    CREATED --> SENT : Procurement sends PO to supplier
    CREATED --> CANCELLED : Procurement cancels
    SENT --> CONFIRMED : Supplier acknowledges
    SENT --> CANCELLED : Procurement cancels
    CONFIRMED --> PARTIALLY_DELIVERED : Some items received
    CONFIRMED --> DELIVERED : All items received
    PARTIALLY_DELIVERED --> DELIVERED : Remaining items received
    DELIVERED --> CLOSED : Supplier evaluated, PO closed
    CANCELLED --> [*]
    CLOSED --> [*]
```

| Status | Meaning |
|---|---|
| CREATED | PO generated from an approved requisition |
| SENT | Sent to the supplier |
| CONFIRMED | Supplier has acknowledged the order |
| PARTIALLY_DELIVERED | Some items received (`received_quantity` < `quantity`) |
| DELIVERED | All items received |
| CLOSED | Supplier performance recorded; nothing more to do |
| CANCELLED | Cancelled before delivery |

Every status change is stored in `po_status_history` (who, when, from → to), which gives a full delivery timeline for tracking and analytics.

---

## 3. Approval sequence (end to end)

```mermaid
sequenceDiagram
    actor E as Employee
    participant F as Frontend
    participant R as Requisition Service
    participant A as Approval Engine
    participant N as Notification Service
    actor M as Manager
    actor P as Procurement Officer
    actor Fi as Finance
    participant PO as PO Service

    E->>F: Fill and submit requisition
    F->>R: POST /api/requisitions/{id}/submit
    R->>A: Create approval steps (rules by amount)
    A->>N: Notify manager
    N-->>M: Approval pending
    M->>A: Approve (level 1)
    A->>N: Notify procurement
    N-->>P: Approval pending
    P->>A: Approve (level 2)
    alt Amount >= Rs 1,00,000
        A->>N: Notify finance
        N-->>Fi: Approval pending
        Fi->>A: Approve (level 3)
    end
    A->>R: Mark requisition APPROVED
    R->>N: Notify employee
    N-->>E: Requisition approved
    P->>PO: Create purchase order
    PO->>R: Mark requisition CONVERTED_TO_PO
    PO->>N: Notify employee and supplier
```

If any approver **rejects** or **returns** the request, the flow stops at that level. The requisition becomes REJECTED or RETURNED, and the employee is notified with the approver's comment.

---

## 4. Routing rules

The approval levels a requisition needs depend on its **total amount**. The rules are stored in the `approval_rules` table, so they can change without changing code.

| Level | Approver | Applies when | Time limit (SLA) | If overdue |
|---|---|---|---|---|
| L1 | Manager (requester's reporting manager) | All requests | 48 hours | Escalate to Admin |
| L2 | Procurement Officer | All requests | 48 hours | Escalate to procurement lead |
| L3 | Finance | Total ≥ Rs 1,00,000 | 72 hours | Escalate to finance head |

### Rules
1. **Level order:** levels are processed one after another (L1 → L2 → L3). The next level becomes PENDING only after the previous one is APPROVED.
2. **Comments:** rejecting or returning a request requires a comment.
3. **Escalation:** each approval step has a due time (`created_at + sla_hours`). A scheduled job checks for overdue PENDING steps, marks them ESCALATED, assigns them to the escalation contact and sends a notification.
4. **Budget check:** when a requisition is submitted, if the department's remaining budget (`allocated − committed − consumed`) is less than the requested amount, the request is flagged for Finance. Finance approval (L3) is then required even below Rs 1,00,000.
5. **Budget update:** on final approval, the amount is added to `committed_amount`; when the PO is closed, it moves to `consumed_amount`.

### Approval step statuses (`approval_steps` table)

| Status | Meaning |
|---|---|
| WAITING | A later level; not active yet |
| PENDING | The current level, waiting for the approver |
| APPROVED / REJECTED / RETURNED | Approver's decision |
| ESCALATED | Time limit passed; reassigned |
| SKIPPED | Not needed (e.g. L3 for amounts below the threshold) |

---

## 5. Example

Rahul (IT) requests 5 laptops at Rs 50,000 each, a total of **Rs 2,50,000**.

1. Rahul submits → status **PENDING_MANAGER**; steps created: L1 (PENDING), L2 (WAITING), L3 (WAITING, because the total is ≥ Rs 1,00,000).
2. Manager approves → **PENDING_PROCUREMENT**.
3. Procurement approves → **PENDING_FINANCE**.
4. Finance approves → **APPROVED**; Rs 2,50,000 is added to IT's committed budget.
5. Procurement creates a PO → requisition **CONVERTED_TO_PO**, PO **CREATED** → **SENT** → **CONFIRMED** → **DELIVERED** → **CLOSED**.

For a request of Rs 40,000, the L3 step is **SKIPPED** and the requisition becomes APPROVED after L2.
