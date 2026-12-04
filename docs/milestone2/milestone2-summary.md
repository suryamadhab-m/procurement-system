# Milestone 2 – Summary Report

**Project:** Enterprise Procurement System (Infosys Springboard Virtual Internship 7.0 · Vidzai Digital)
**Milestone:** 2 – Procurement workflow (weeks 3–4)
**Status:** Complete. All code merged into `main` (PRs #8–#18).

## 1. What was delivered

| Deliverable | What it covers | Status |
|---|---|---|
| Supplier management | Register, update, verify, suspend and blacklist suppliers; GST validation; category links | Done |
| Requisition workflow | Draft with line items, edit, submit, cancel; server-side totals; PR numbers (`PR-2026-00001`) | Done |
| Approval process | Rule-based L1 Manager → L2 Procurement → L3 Finance; approve, reject, return; SLA due dates; budget commit | Done |
| Users, audit, notifications | User and role management, BCrypt passwords, audit trail, in-app notifications | Done |
| Testing and documentation | 35 JUnit tests, 122-check Postman run, one guide per module, OpenAPI export | Done |

## 2. Approval rules (from the `approval_rules` table)

| Level | Approver | When | SLA |
|---|---|---|---|
| L1 | Requester's manager | Every request | 48 h |
| L2 | Procurement officer | Every request | 48 h |
| L3 | Finance | Amount ≥ ₹1,00,000, or department budget short | 72 h |

Rejecting closes the request and skips the remaining levels. Returning sends it back to the requester, who edits and resubmits; approval restarts at L1. Nobody can approve their own request.

## 3. New APIs (25)

| Module | Endpoints |
|---|---|
| Suppliers | 5 |
| Categories | 2 |
| Requisitions | 6 |
| Approvals | 5 |
| Users | 4 |
| Audit log | 1 |
| Notifications | 2 |

Errors follow one format through the global handler: 400 bad input, 403 not allowed, 404 not found, 409 wrong state.

## 4. Testing

- **JUnit 5:** 35 tests in 8 classes (H2 in-memory database, MockMvc). All pass.
- **Postman end-to-end:** `postman/m2/Milestone-2-End-to-End.postman_collection.json`, 9 folders: setup, supplier onboarding, scenarios A–D, permission and state checks, audit and notifications, requisition checks. **122/122 passed**, 0 failed, average 67 ms ([summary](../../postman/results/m2-e2e-run-summary.png)).

Scenarios covered:

| Scenario | Amount | Result |
|---|---|---|
| A | ₹2,50,000 | Approved at L1, L2 and L3 |
| B | ₹40,000 | Approved at L1 and L2; L3 skipped |
| C | ₹60,000 | Returned by the manager, edited, resubmitted |
| D | ₹1,20,000 | Rejected at L2; L3 skipped |

## 5. Team contribution

| Member | Work |
|---|---|
| Surya (team lead) | Shared foundation (entities, repositories, exceptions), approval engine and approval APIs, integration, end-to-end Postman collection, documentation, PR reviews. Also covered Vedant's planned approval API testing. |
| Shahiti | Supplier and category module |
| Tejas | Requisition workflow module |
| Amar | Users, roles, audit log and notifications |

## 6. Next: Milestone 3

Purchase orders from approved requisitions (`CONVERTED_TO_PO`), reporting on spend and approval turnaround, and a React frontend. Milestone 4 replaces the `X-User-Id` header with JWT login and covers deployment.
