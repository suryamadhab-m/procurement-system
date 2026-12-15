# Milestone 3: Purchase order creation

A purchase order (PO) is created by Procurement from a fully APPROVED
requisition. It fixes the supplier, the agreed unit prices, GST and the expected
delivery date. Creating the PO turns the requisition into `CONVERTED_TO_PO`.

Owner: Surya (shared foundation PR #20, PO creation PRs #22 and #23).
Later status changes (send, confirm, receive, close, cancel, reminder) and the
supplier rating are in `PurchaseOrderLifecycleService` (Shahiti, PR #27).

## Endpoints

Every route needs the `X-User-Id` header until JWT authentication (Milestone 4).

| Method | Path | Who | Behavior |
|---|---|---|---|
| POST | `/api/purchase-orders` | PROCUREMENT_OFFICER, ADMIN | Create a PO from an APPROVED requisition, returns 201 |
| GET | `/api/purchase-orders?status=` | PROCUREMENT_OFFICER, FINANCE, ADMIN, MANAGER | All POs, newest first, optional status filter |
| GET | `/api/purchase-orders/{id}` | The roles above, plus the requester of the requisition | One PO with its items |

Example request body:

```json
{
  "requisitionId": 5,
  "supplierId": 1,
  "expectedDeliveryDate": "2026-12-20",
  "paymentTerms": "Net 30",
  "deliveryAddress": "Vidzai Digital, IT floor, Bhubaneswar",
  "items": [
    { "requisitionItemId": 9, "quantity": 5, "unitPrice": 48500, "taxPercent": 18 }
  ]
}
```

Related lifecycle endpoints on the same path (PROCUREMENT_OFFICER, ADMIN):

| Method | Path | Purpose |
|---|---|---|
| PATCH | `/api/purchase-orders/{id}/status` | `SENT`, `CONFIRMED`, `CANCELLED` or `CLOSED` |
| POST | `/api/purchase-orders/{id}/receipts` | Record received quantities (partial or full delivery) |
| POST | `/api/purchase-orders/{id}/evaluation` | Rate the supplier after delivery |
| GET | `/api/purchase-orders/{id}/timeline` | Status history of the PO |
| POST | `/api/purchase-orders/{id}/reminder` | Remind the supplier about a sent PO |

## Rules on create

Checked in this order inside one `@Transactional` method, so either everything
is saved or nothing is.

| # | Rule | Error |
|---|---|---|
| 1 | The user must be PROCUREMENT_OFFICER or ADMIN | 403 |
| 2 | The requisition must exist | 404 |
| 3 | The requisition must be APPROVED | 409 |
| 4 | The requisition must not already have a PO (a CANCELLED PO does not count) | 409 |
| 5 | The supplier must exist | 404 |
| 6 | The supplier must be ACTIVE | 400 |
| 7 | Each item must belong to this requisition and appear only once | 400 |
| 8 | An item's quantity cannot be more than the requested quantity | 400 |
| 9 | Body validation: delivery date in the future, quantity and price above zero, GST 0–28 %, at least one item | 400 |

- Item name and unit are copied from the requisition item; price and GST are
  agreed with the supplier and come from the request. GST defaults to 18 %.
- If payment terms are left blank, the supplier's own payment terms are used.
- PO numbers follow `PO-<year>-<5 digits>`, for example `PO-2026-00001`.

## Totals

All money uses `BigDecimal`, rounded to 2 decimals (HALF_UP).

- Line total = quantity × unit price (before GST)
- Line GST = line total × GST % ÷ 100
- Sub-total = sum of line totals; tax = sum of line GST; grand total = sub-total + tax

Example: 5 laptops × ₹48,500 = ₹2,42,500 + 18 % GST ₹43,650 = **₹2,86,150**.

## What else happens on create

- Requisition status becomes `CONVERTED_TO_PO`. If the PO is later cancelled,
  the lifecycle service sets it back to `APPROVED`.
- First timeline entry in `po_status_history` (none → CREATED) through `PoHistoryService`.
- Audit log entry `PO_CREATED` for `PURCHASE_ORDER`.
- The requester gets a notification: "PO created: PO-2026-00001".
- The budget is not changed here. Money is committed when the requisition is
  approved and moves from committed to consumed when the PO is CLOSED
  (`BudgetService.consume`).

## Shared foundation (PR #20)

| Table / class | Purpose |
|---|---|
| `purchase_orders` / `PurchaseOrder` | PO header, totals, status, dates |
| `po_items` / `PoItem` | Lines with quantity, price, GST, line total, received quantity |
| `po_status_history` / `PoStatusHistory` | Timeline of every status change |
| `supplier_performance` / `SupplierPerformance` | One rating per PO (on-time, quality, price) |
| `PoStatus` | CREATED → SENT → CONFIRMED → PARTIALLY_DELIVERED → DELIVERED → CLOSED; CANCELLED before delivery |

`WebConfig` allows the React app on `http://localhost:5173` to call `/api/**` (CORS).

## Verification

`PurchaseOrderServiceTest` (7 tests) covers correct totals and the requisition
becoming CONVERTED_TO_PO, a requisition that is not approved, a second PO for the
same requisition, an inactive supplier, a quantity above the requested one, an
employee trying to create a PO, and who can view a PO.
`PurchaseOrderControllerTest` (2 tests) covers HTTP 201 and the 400 for a PO
without items.

```text
mvn -Dtest=PurchaseOrderServiceTest,PurchaseOrderControllerTest test
```

The full flow (create, send, confirm, partial and full receipt, rating, close)
is also covered by the Milestone 3 Postman collection in `postman/m3/`.
