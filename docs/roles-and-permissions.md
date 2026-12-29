# 🔐 Roles and permissions (current)

> Replaces the Milestone 1 plan in [`role-permission-matrix.md`](role-permission-matrix.md) for the running system.
> The same summary is shown in the app on **Roles & access** (sidebar).

The system has **six roles**. Every page checks the role in the frontend, and every API checks it again in the backend (`@PreAuthorize` on controllers and `requireAnyRole` in services), so each person sees and does only what their job needs.

**The flow in one line:** Employee raises a request → Manager (level 1) → Procurement (level 2) → Finance (level 3, for ₹1,00,000 or more or when the budget is short) → the system creates the PO and emails the supplier → the supplier delivers and sends an invoice → Finance checks and pays it.

## Who does what

| Role | Demo user | Can do | Cannot do |
|---|---|---|---|
| **Employee** | Rahul Sharma | Raise and follow requisitions; get dispatch and delivery updates; raise complaints | Approve; see POs, suppliers or payments |
| **Manager** | Anita Rao | Level 1 approval for their own department; hand approvals to a colleague while on leave; department reports and live orders; raise requisitions and complaints | Create POs; manage suppliers or payments |
| **Procurement Officer** | Vikram Das | Level 2 approval; watch automatic POs and create a PO by hand when no supplier has stock; register, suspend and blacklist suppliers; manage catalogs; evaluate suppliers; handle delivery, quality and supplier-conduct complaints; view invoices | Approve new suppliers; approve or pay invoices; audit log |
| **Finance** | Neha Gupta | Level 3 approval (this triggers the automatic PO); check invoices against PO and goods received, approve or reject; record payments (NEFT, RTGS, IMPS, cheque); handle payment complaints; budgets, reports, audit log | Create POs; manage suppliers |
| **Admin** | System Admin | Approve or reject new suppliers; reactivate suppliers; decide supplier exit requests; users and roles; **Settings** (supplier scoring weights, approval limits and deadlines, escalation); receives overdue approvals; handle portal and other complaints and act on any complaint; everything Procurement and Finance can do | Act as a supplier in the portal |
| **Supplier** | Sanjay Mohanty (Apex IT) | Own orders only: accept, process, dispatch, record deliveries; own catalog; submit invoices and follow payment; raise complaints; ask to end the partnership | See other suppliers' data or company pages |

## Key decisions and who makes them

| Decision | Who |
|---|---|
| Approve a requisition | Manager → Procurement → Finance (by amount) |
| Choose the supplier and create the PO | The system (automatic), or Procurement when no supplier qualifies |
| Make a new supplier active | **Admin** (Procurement registers it) |
| Suspend or blacklist a supplier | Procurement or Admin |
| End a partnership at the supplier's request | **Admin** (only when the supplier has no open orders) |
| Approve an invoice and pay the supplier | **Finance** (or Admin) |

## Who handles complaints

| Complaint category | Team |
|---|---|
| Delivery, quality, supplier conduct | Procurement |
| Payment | Finance |
| Portal / app issue, other | Admin |

Admin can see and act on every complaint. The person who raised a complaint closes it, or reopens it if the problem remains.

## Deadlines, escalation and delegation

- **Deadlines:** each approval level has a deadline in hours (Admin → Settings). Level 1 and 2: 48 h, level 3: 72 h by default.
- **Escalation:** every 15 minutes the system checks for approvals past their deadline. The approver gets a reminder and the step is escalated to the Admin, who can approve, reject or return it. The action is recorded as "(escalated to …)". Admin can switch this off or run the check at once.
- **Delegation:** an approver going on leave hands their approvals to a colleague with the same role, or to an Admin, for chosen dates (Approvals → Hand over approvals). The colleague sees those approvals marked "For …", and the action is recorded "(on behalf of …)".
