# ➕ Additions after the Milestone 4 review

Five changes asked for in the mentor review.

| # | Asked for | What was built |
|:---:|---|---|
| 1 | Complaint box | Staff and suppliers raise complaints. The category picks the team: delivery, quality and supplier conduct → Procurement; payment → Finance; portal and other → Admin. Flow: Open → In progress → Resolved → Closed, or reopened by the person who raised it. |
| 2 | Supplier approval by Admin | Procurement registers suppliers; only **Admin** can approve (make ACTIVE), reject, or reactivate them. Admin gets a notification and a red badge on **Suppliers**. |
| 3 | Clear roles | **Roles & access** page in the app, and [`roles-and-permissions.md`](../roles-and-permissions.md). |
| 4 | Supplier can end the partnership | In the portal (**Partnership**), the supplier sends a reason and last working day. Admin approves or rejects it on **Suppliers → Exit requests**. Approval needs zero open orders; the supplier becomes **INACTIVE** (no new orders, catalog switched off; history kept). |
| 5 | Payments and who looks after them | Supplier submits an invoice after delivery. **Finance** checks it against the PO and the goods received (three-way match), approves or rejects it, then records the payment (NEFT, RTGS, IMPS or cheque, reference, date). Due date = invoice date + payment terms (NET_30 = 30 days); overdue invoices are flagged. No real money moves in the app. |

## New tables (25 in total)

`supplier_exit_requests`, `complaints`, `invoices`. The supplier status list adds `INACTIVE`. Because `suppliers` changed, start from a fresh database: `docker compose down -v` then `docker compose up -d --build`.

## New endpoints

| Method | Path | Who |
|---|---|---|
| POST / GET | `/api/complaints` | Everyone (list shows own + team's; Admin all) |
| GET | `/api/complaints/{id}` | Raiser or handling team |
| POST | `/api/complaints/{id}/start`, `/resolve` | Handling team or Admin |
| POST | `/api/complaints/{id}/close`, `/reopen` | The person who raised it |
| PATCH | `/api/suppliers/{id}/status` | Procurement: suspend, blacklist. Admin: approve, reject, reactivate |
| GET | `/api/supplier/partnership` | Supplier |
| POST | `/api/supplier/partnership/exit`, `/exit/{id}/withdraw` | Supplier |
| GET | `/api/supplier-exits?status=` | Admin, Procurement (read) |
| POST | `/api/supplier-exits/{id}/approve`, `/reject` | Admin |
| GET / POST | `/api/supplier/invoices` | Supplier |
| GET | `/api/supplier/invoices/billable` | Supplier |
| GET | `/api/invoices?status=` | Finance, Admin, Procurement (read) |
| POST | `/api/invoices/{id}/approve`, `/reject`, `/pay` | Finance, Admin |

Menu badges (`GET /api/notifications/counts`) also return `supplierDecisions` (Admin), `complaintsWaiting` and `invoicesToProcess` (Finance, Admin).

## Tests

`Milestone5FeaturesTest`: Admin-only supplier approval, Procurement can still suspend, exit approval and the open-order block, complaint routing and closing, supplier payment complaints going to Finance, invoice amount check against goods received, approval and payment, and no invoice before delivery.
