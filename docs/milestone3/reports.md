# Milestone 3: Procurement reports

The report APIs aggregate purchase orders, supplier evaluations and yearly department budgets. Every endpoint requires `X-User-Id`.

## Endpoints

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/reports/spend?groupBy=department&from=2026-04-01&to=2027-03-31` | Spend grouped by department, category or supplier |
| GET | `/api/reports/supplier-performance` | Average supplier scorecards |
| GET | `/api/reports/budget-utilization` | Department budget allocation and utilization |
| GET | `/api/reports/{type}/export?format=pdf` | Download a PDF report |
| GET | `/api/reports/{type}/export?format=xlsx` | Download an Excel workbook |

Supported export types are `spend`, `supplier-performance` and `budget-utilization`. Spend exports also require `groupBy`, `from` and `to`.

## Business rules

- Spend uses purchase-order `orderDate` and `grandTotal`, includes both date endpoints, and excludes cancelled orders.
- `groupBy` accepts `department`, `category` or `supplier`. The group key is the corresponding business code.
- The spend report's budget amount and percentage are populated only when grouped by department. The percentage is spend divided by the current fiscal-year allocation.
- Budget utilization is for the current Indian fiscal year. Utilized funds are committed plus consumed; available funds are allocated minus both.
- Supplier scorecards average recorded evaluations by supplier and include only suppliers with evaluations.
- Managers are restricted to their own department for spend and budget reports. Procurement, Finance and Admin can view all departments. Supplier performance is available to Procurement, Finance and Admin.
- JSON APIs use the shared `ApiResponse` wrapper. Export endpoints return PDF or XLSX attachment bytes.

## Validation

Spend reports require `from` and `to`, with `from` on or before `to`. Invalid grouping, report type or export format returns HTTP 400. Users without the required role receive HTTP 403.

## Tests

`ReportControllerTest` covers spend aggregation, manager department scoping, budget scoping, invalid filters, supplier score aggregation and role access, and PDF/XLSX downloads.
