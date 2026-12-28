# Milestone 3: Frontend setup

The React app lives in the `frontend/` folder of the same repository. It talks
to the Spring Boot API on port 8080 and follows the team mockup: navy sidebar,
sand background, amber accents, Inter for text and Space Grotesk for headings.

Owner: Surya (skeleton, design kit and layout, PR #21). Module screens were
added by Amar (requisitions, approvals, audit log, notification bell),
Shahiti (purchase orders, suppliers) and Tejas (dashboard, reports).

## Stack

| Part | Choice |
|---|---|
| Build tool | Vite |
| UI | React 19 |
| Styling | Tailwind CSS v4 (`@tailwindcss/vite`), colours and fonts in `src/index.css` |
| Routing | react-router-dom 7 |
| HTTP | axios |
| Charts | Recharts |
| Icons | lucide-react |

## Run it

Prerequisites: Node.js LTS and the backend running on `http://localhost:8080`.

```text
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Without a signed-in user the app opens `/sign-in`.
`npm run build` creates a production build in `frontend/dist` (not committed).

On Windows, if PowerShell says "running scripts is disabled", use a Command
Prompt terminal or run once:
`Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`.

## Folder structure

```text
frontend/src
├── api/                  client.js (axios, JWT bearer token, errorMessage, unwrap),
│                         requisitions.js, approvals.js
├── lib/                  format.js (₹ and dates), status.js (badge colours),
│                         roles.js, nav.js (sidebar links and role rules)
├── components/ui/        shared design kit (change only with the team)
├── components/layout/    Layout, Sidebar, Topbar, UserSwitcher, NotificationBell,
│                         ComingSoon, userContext
├── components/po/        PoActions (lifecycle buttons on the PO detail page)
├── components/reports/   spend, budget and supplier report panels, export buttons
├── pages/                one file per screen
├── App.jsx               all routes
└── main.jsx              BrowserRouter + ToastProvider
```

## Sign-in and the acting user

Milestone 3 originally used demo-user cards and the `X-User-Id` header. The
current Milestone 4 sign-in page sends email and password to
`POST /api/auth/login`, stores the returned JWT, and sends it as
`Authorization: Bearer <token>` on API calls. The top-right account menu signs
out by clearing the token.

`Layout.jsx` loads the signed-in user from `GET /api/auth/me` and shares it
through `useCurrentUser()`. An expired or invalid token returns the user to
sign-in; if the server is unavailable it shows "Can't reach the server".
If login returns `otpRequired: true` and a `challengeId`, the page asks for a
6-digit code and posts `{ "challengeId": "...", "code": "..." }` to
`POST /api/auth/verify-otp`. It also supports the server-enforced resend
cooldown and expiry timer, plus password reset at `/forgot-password`.

The sign-in page includes selectable demo accounts (all use `Demo@123`).
Supplier accounts are directed to `/supplier/orders` in a supplier-only shell;
they use `GET /api/supplier/orders`, can open order details and update
fulfillment status, and do not see staff menus. Their **My catalog** page reads
and updates only their own products.

## Pages and roles

The sidebar hides links a role cannot use, and opening such a page directly
shows "You don't have access to this page". The rules are in `src/lib/nav.js`;
the backend checks the same roles again on every API call.

| Page | Route | Visible to | Owner |
|---|---|---|---|
| Dashboard | `/dashboard` | Everyone (employees see only their own data) | Tejas |
| Requisitions | `/requisitions`, `/requisitions/new`, `/requisitions/:id` | Everyone | Amar |
| Approvals | `/approvals` | Manager, Procurement, Finance, Admin | Amar |
| Purchase Orders | `/purchase-orders`, `/purchase-orders/new`, `/purchase-orders/:id` | Procurement, Finance, Admin | Shahiti |
| Suppliers | `/suppliers` | Procurement, Finance, Admin | Shahiti |
| Reports | `/reports` | Manager, Procurement, Finance, Admin | Tejas |
| Audit Log | `/audit-log` | Finance, Admin | Amar |
| Supplier portal | `/supplier/orders`, `/supplier/orders/:id`, `/supplier/catalog` | Supplier | Tejas |

The search box in the top bar sends `PO-…` numbers to `/purchase-orders?q=` and
anything else to `/requisitions?q=`. The bell next to it shows the unread
notification count.

## Design kit (`src/components/ui`)

| Component | Use |
|---|---|
| `Button` | `variant` primary, secondary, danger, accent, success; `icon`, `loading` |
| `Card` | White card with hover lift; `dark` for the navy card |
| `PageHeader` | `title`, `subtitle`, `actions` (buttons on the right) |
| `StatusBadge` | Coloured pill for any status, for example `PARTIALLY_DELIVERED` |
| `Avatar` | Initials in a colour picked from the name; `size`, `round` |
| `FilterChips` | Filter buttons with counts above a list |
| `CountUp` | Numbers that roll up; `money` or `suffix="%"` |
| `DataTable` | Sortable table with loading and empty states and row click |
| `Dialog` | Popup that closes with Esc, an outside click or X |
| `Toast` / `useToast()` | `toast("Approved")` or `toast("message", "error")` |
| `Skeleton`, `EmptyState` | Loading blocks and the empty-list illustration |
| `ChartTooltip` | Recharts tooltip with ₹ and % of total |

Formatting helpers in `src/lib/format.js`: `formatINR`, `formatShortINR`,
`formatDate` (04 Dec 2026) and `formatDateTime`.

## Adding or changing a page

1. Work in your own page file in `src/pages` and, if needed, your own
   `components/<module>` folder.
2. Load data with the client, show a `Skeleton` while loading, then a
   `DataTable` or an `EmptyState`, and a toast after every action:

```jsx
import { useEffect, useState } from "react";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import DataTable from "../components/ui/DataTable";
import { useToast } from "../components/ui/toastContext";

export default function Example() {
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const toast = useToast();

  useEffect(() => {
    api.get("/suppliers")
      .then((res) => setRows(unwrap(res)))
      .catch((err) => toast(errorMessage(err), "error"))
      .finally(() => setLoading(false));
  }, [toast]);

  return (
    <>
      <PageHeader title="Suppliers" subtitle="Registered suppliers" />
      <DataTable loading={loading} rows={rows} columns={[
        { key: "supplierCode", header: "Code", sortable: true },
        { key: "legalName", header: "Name", sortable: true },
      ]} />
    </>
  );
}
```

3. Check against the mockup and the Milestone 3 interaction standards: loading
   and empty states, toasts, ₹ formatting, works at 1366×768, no console errors.

## Team rules

- Change only your own pages and `components/<module>` folder. Ask before
  changing `components/ui`, `components/layout`, `lib` or `App.jsx`.
- Never commit `node_modules`, `dist` or any `.env` file (covered by
  `frontend/.gitignore`).
- Run Git commands from the `procurement-system` folder, not from `frontend`.

## Troubleshooting

| Problem | Fix |
|---|---|
| "Could not load the demo users" or a CORS error | Start or restart the backend on port 8080 |
| "Failed to resolve import …" | Run `npm install` in `frontend` |
| Blank page | Open F12 → Console and read the first red error |
| Signed in as a user that no longer exists | The app returns to sign-in by itself; pick a user again |
