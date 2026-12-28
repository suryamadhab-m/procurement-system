# Supplier portal

Supplier-role accounts are routed to `/supplier/orders` and receive a separate
shell with only **My orders** and **My catalog** navigation. Staff routes are
not shown to suppliers, and supplier routes redirect staff accounts back to the
dashboard.

## My orders

- `GET /api/supplier/orders` lists only purchase orders for the signed-in
  supplier. Selecting a row opens `/supplier/orders/:id`.
- `GET /api/supplier/orders/{id}` returns 404 when the order is not associated
  with that supplier.
- `POST /api/supplier/orders/{id}/accept` moves `SENT` to `CONFIRMED` (shown as
  Accepted).
- `POST /api/supplier/orders/{id}/processing` moves `CONFIRMED` to `PROCESSING`.
- `POST /api/supplier/orders/{id}/dispatch` accepts
  `{ "trackingReference": "..." }` and moves `PROCESSING` to `DISPATCHED`.
- `POST /api/supplier/orders/{id}/deliveries` accepts
  `{ "lines": [{ "poItemId": 1, "quantityReceived": 2 }] }`. The service checks
  that the order was dispatched and prevents received quantities exceeding the
  ordered quantity. Status becomes `PARTIALLY_DELIVERED` or `DELIVERED`.

Each supplier action records status history and an audit row, and notifies the
procurement role. Dispatch and delivery also notify the requester. The
controller uses `SupplierOrdersController` to avoid colliding with
`SupplierPortalController`.

## My catalog

`/supplier/catalog` reads `GET /api/supplier-portal/catalog` and edits the
supplier's own product price, available stock and lead time using
`PATCH /api/supplier-portal/catalog/{id}`. The backend checks the supplier
role and returns 404 for catalog products linked to a different supplier.
