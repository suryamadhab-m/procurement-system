# Milestone 3: Procurement reports

The report APIs aggregate purchase orders, supplier evaluations and yearly department budgets. Every endpoint requires `X-User-Id`.

## Endpoints

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/dashboard/summary` | Role-aware requisition, approval, PO, budget and spend summary |
| GET | `/api/reports/spend?groupBy=department&from=2026-04-01&to=2027-03-31` | Spend grouped by department, category, supplier or month |
| GET | `/api/reports/supplier-performance` | Average supplier scorecards |
| GET | `/api/reports/budget-utilization` | Department budget allocation and utilization |
| GET | `/api/reports/{type}/export?format=pdf` | Download a PDF report |
| GET | `/api/reports/{type}/export?format=xlsx` | Download an Excel workbook |

Supported export types are `spend`, `supplier-performance` and `budget-utilization`. Spend exports also require `groupBy`, `from` and `to`.

## Dashboard

The Dashboard page calls `GET /api/dashboard/summary` with the required `X-User-Id` header. It shows a greeting and fiscal year, requisition and pending-approval counts, and—when available to the user's role—purchase-order, spend and budget KPIs.

- Managers see requisitions, purchase orders, spend and budget data scoped to their department. Procurement, Finance and Admin can view company-wide dashboard data.
- Employees see only their own requisition and pending-approval activity. Company-wide purchase-order, spend and budget figures, charts, delivery details and recent purchase orders are not shown.
- Non-Employee users can view spend as a bar chart grouped by department or month. The monthly view requests `/api/reports/spend` for the current Indian fiscal year.
- The dashboard also shows purchase-order counts by status, the next upcoming delivery when one exists, and the five most recently created purchase orders visible to the user's role.
- Purchase-order detail navigation is available to Procurement, Finance and Admin. Supplier reminder actions are available to Procurement and Admin and use `POST /api/purchase-orders/{id}/reminder`.

## Business rules

- Spend uses purchase-order `orderDate` and `grandTotal`, includes both date endpoints, and excludes cancelled orders.
- `groupBy` accepts `department`, `category`, `supplier` or `month`. Month keys use `yyyy-MM` and are ordered chronologically; other group keys use the corresponding business code.
- Spend date parameters are optional. Missing bounds default to the current Indian fiscal year; `from` must be on or before `to`.
- The spend report's budget amount and percentage are populated only when grouped by department. The percentage is spend divided by the current fiscal-year allocation.
- Budget utilization is for the current Indian fiscal year. Utilized funds are committed plus consumed; available funds are allocated minus both.
- Supplier scorecards average recorded evaluations by supplier and include only suppliers with evaluations.
- Managers are restricted to their own department for spend and budget reports. Procurement, Finance and Admin can view all departments. Supplier performance is available to Procurement, Finance and Admin.
- Dashboard requisition counts follow role visibility (including requester-only counts for Employees). Manager PO, spend and budget summary data is restricted to their department. Approval counts include only approvals visible in the user's pending queue, with `dueSoon` counting deadlines within the next 24 hours.
- JSON APIs use the shared `ApiResponse` wrapper. Export endpoints return PDF or XLSX attachment bytes.

## Validation

Spend reports accept optional `from` and `to` dates, with `from` on or before `to`. Invalid grouping, report type or export format returns HTTP 400. Users without the required role receive HTTP 403.

## Tests

`ReportControllerTest` covers spend aggregation, monthly totals and ordering, manager department scoping, employee-only requisition counts, a ten-hour approval deadline, invalid filters, supplier score aggregation and role access, and PDF/XLSX downloads.
