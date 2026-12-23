# Milestone 3: Purchase order lifecycle and supplier evaluation

The purchase order lifecycle manages the status changes after a PO is created. Procurement can send and confirm orders, record partial or complete goods receipts, cancel or close orders, and send supplier reminders. Supplier evaluation records the supplier's performance after delivery.

Owner: Shahiti (Purchase Order Lifecycle and Supplier Evaluation, PR #27).

## Endpoints

Every route requires the `X-User-Id` header until JWT authentication (Milestone 4).

| Method | Path | Who | Behavior |
|---|---|---|---|
| PATCH | `/api/purchase-orders/{id}/status` | PROCUREMENT_OFFICER, ADMIN for lifecycle status actions | Send, confirm, cancel or close a PO |
| POST | `/api/purchase-orders/{id}/receipts` | PROCUREMENT_OFFICER, ADMIN | Record received quantities |
| POST | `/api/purchase-orders/{id}/evaluation` | User identified by `X-User-Id` | Evaluate supplier performance |
| GET | `/api/purchase-orders/{id}/timeline` | User identified by `X-User-Id` | Retrieve the PO status history |
| POST | `/api/purchase-orders/{id}/reminder` | PROCUREMENT_OFFICER, ADMIN | Record and return a supplier reminder |

The status endpoint accepts `SENT`, `CONFIRMED`, `CANCELLED` or `CLOSED`. Status values are trimmed and converted to uppercase before processing.

## Lifecycle rules

| Action | Allowed current status | New status | Behavior |
|---|---|---|---|
| Send | CREATED | SENT | Records that the PO was sent to the supplier |
| Confirm | SENT | CONFIRMED | Records supplier confirmation time |
| Cancel | CREATED, SENT, CONFIRMED | CANCELLED | Requires remarks and returns the requisition to APPROVED |
| Receive goods | CONFIRMED, PARTIALLY_DELIVERED | PARTIALLY_DELIVERED or DELIVERED | Updates received quantities |
| Close | DELIVERED | CLOSED | Consumes the PO amount from the department budget |

- A PO cannot be cancelled after delivery or from any status other than CREATED, SENT or CONFIRMED.
- Cancellation remarks are mandatory.
- Goods can be received only for CONFIRMED or PARTIALLY_DELIVERED POs.
- Received quantities must be positive and cannot exceed the ordered quantity for an item.
- A PO becomes DELIVERED when all its items have been fully received. Otherwise, it becomes PARTIALLY_DELIVERED.
- The delivery timestamp is recorded when all items have been received.
- A PO can be closed only after it reaches DELIVERED.
- Closing consumes the PO grand total through `BudgetService.consume`.

## Goods receipt request

`POST /api/purchase-orders/{id}/receipts`

Example request:

```json
{
  "items": [
    {
      "poItemId": 10,
      "quantityReceived": 2
    }
  ]
}
```

Validation rules:

- At least one receipt line is required.
- `poItemId` is mandatory.
- `quantityReceived` is mandatory and must be at least 0.01.
- Each PO item must belong to the specified purchase order.
- The cumulative received quantity cannot exceed the ordered quantity.

Partial receipts can be submitted in multiple requests until all ordered quantities are received.

## Supplier evaluation

`POST /api/purchase-orders/{id}/evaluation`

A supplier can be evaluated only after the associated PO reaches DELIVERED or CLOSED.

Example request:

```json
{
  "onTimeScore": 5,
  "qualityScore": 4,
  "priceScore": 4,
  "remarks": "Good quality and timely delivery"
}
```

| Field | Validation |
|---|---|
| `onTimeScore` | Minimum 1, maximum 5 |
| `qualityScore` | Minimum 1, maximum 5 |
| `priceScore` | Minimum 1, maximum 5 |
| `remarks` | Maximum 500 characters |

- Each purchase order can be evaluated only once.
- Evaluation details are stored in `supplier_performance`.
- Overall score = (on-time score + quality score + price score) ÷ 3.
- Overall score is rounded to 2 decimal places using `HALF_UP`.
- Supplier rating is recalculated as the average of its recorded evaluation scores.
- The evaluation records the user who performed it.
- An audit log entry `SUPPLIER_EVALUATED` is created for the supplier.

## Supplier reminders

`POST /api/purchase-orders/{id}/reminder`

Reminders are allowed only when the PO status is:

- SENT
- CONFIRMED
- PARTIALLY_DELIVERED

The service returns a reminder message containing the supplier name and PO number and records an audit log entry named `PO_REMINDER_SENT`.

## Timeline and audit history

`GET /api/purchase-orders/{id}/timeline`

- Retrieves the PO status history ordered by record ID ascending.
- Each timeline entry includes the previous status, new status, user ID, remarks and timestamp.
- Lifecycle actions record status history through `PoHistoryService`.
- Audit entries are created for send, confirm, cancel, receipt, close and reminder actions.
- The requester receives notifications for send, confirm, cancel, receipt and close actions.

## Budget impact

- Creating a PO does not consume the budget.
- Receiving goods does not consume the budget.
- Closing a DELIVERED PO calls `BudgetService.consume` using the requisition department, requisition total amount and PO grand total.
- The budget is consumed only during the close operation.

## Verification

The lifecycle and supplier evaluation behavior is covered by the Milestone 3 Postman collection in `postman/m3/`.

```text
postman/m3/Milestone-3-End-to-End.postman_collection.json
```

The lifecycle service also uses transactional methods for state-changing operations.
