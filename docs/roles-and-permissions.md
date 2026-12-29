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
- **Due-soon reminder:** when 75% of a step's time is used (e.g. 36 h of 48 h), the approver gets one "Due soon" reminder. Clicking it opens Approvals.
- **Escalation:** every 15 minutes the system checks for approvals past their deadline. The approver gets a reminder and the step is escalated to the Admin, who can approve, reject or return it. The action is recorded as "(escalated to …)". Admin can switch this off or run the check at once.
- **Delegation:** an approver going on leave hands their approvals to a colleague with the same role, or to an Admin, for chosen dates (Approvals → Hand over approvals). The colleague sees those approvals marked "For …", and the action is recorded "(on behalf of …)".

## PO chat and supplier scorecard

**Chat on a purchase order.** The Procurement Officer (or Admin) and the supplier can message each other on any PO — open the PO, scroll to *Chat with supplier*. The supplier sees the same chat on *My orders → the order*.
- Each new message notifies the other side (bell) and adds to the menu badge (Purchase Orders / My orders) until it is read.
- A supplier only sees the chat of its own orders. Employees, Managers and Finance do not use the chat.
- API: `GET /api/po-messages/{poId}` (also marks the other side's messages read), `POST /api/po-messages/{poId}` with `{ "body": "..." }`.

**Supplier scorecard.** Rating (out of 5), on-time %, quality and price averages, orders (total / delivered / open), late deliveries with the average delay, complaints, and the last 5 evaluations.
- Supplier: *Scorecard* tab in the supplier portal (`GET /api/supplier/scorecard`).
- Procurement, Finance, Admin: click a supplier's name on the Suppliers page (`GET /api/suppliers/{id}/scorecard`).

**Low rating → Admin review.** After every evaluation, if an active supplier's rating falls below the review limit (Admin → Settings, default 2.5 / 5), Admin gets a *Review supplier* notification and the scorecard shows *Under review*. The system only flags it; Admin decides whether to suspend.

## Journey timeline (PR and PO pages)

Every requisition and purchase order page shows the whole journey on one line: request created → submitted → each approval level → fully approved → PO sent → supplier accepted → dispatched → delivered → PO closed → supplier paid. Done steps are dark with a tick, the current step pulses amber (with its due date, or "escalated to …"), a rejected or cancelled step is red, and a level that is not needed (e.g. Finance below the limit) is dashed.
- Whoever can open the requisition can see its journey (employee: own; manager: own department; Procurement, Finance, Admin: all).
- API: `GET /api/requisitions/{id}/journey`.

## Who can see payment records

| Role | Sees | Can do |
|---|---|---|
| Finance | all invoices and payments | approve, reject, pay |
| Admin | all invoices and payments | same as Finance (backup) |
| Procurement Officer | all invoices and payments | view only |
| Supplier | its own invoices only | submit, follow status |
| Employee / Manager | no payments page | the journey shows "Supplier paid" as the last step, without amounts |

Every submit, approve, reject and pay is recorded in the Audit Log.

## Inspection and returns

After delivery (partly or fully delivered, before the PO is closed), the Procurement Officer or Admin inspects the goods on the PO page and can **reject goods**: item, quantity, reason (damaged, wrong item, quality issue, expired, other) and a note. This creates a return `RET-YYYY-NNNNN` and notifies the supplier.
- **Supplier** (My orders → the order): accepts it with a **replacement** or a **credit note**, or **disputes** it with a reason.
- **Procurement** closes it when settled: replacement received, credit note received, or the dispute decided.
- **Invoices:** returned goods cannot be invoiced while the return is open. A credit note keeps them out for good; a received replacement makes them billable again.
- **Closing the PO** is blocked while a return is open.
- Finance can see the returns on a PO (read only). Every step is in the audit log.
- API: `GET/POST /api/returns/po/{poId}`, `POST /api/returns/{id}/close`, supplier `GET /api/supplier/returns/po/{poId}`, `POST /api/supplier/returns/{id}/respond`.

## Quotations (RFQ)

Used when an approved requisition has no PO yet, typically because no catalog supplier had every item in stock (the automatic PO was skipped and Procurement was notified).
1. **Procurement Officer / Admin** → *Quotations → Request quotations* (or *Request quotations* on the requisition page): choose the requisition, 2–5 active suppliers, the last date for quotes and an optional note. This creates `RFQ-YYYY-NNNNN`; the suppliers are notified.
2. **Supplier** → *Quotations* in the portal: enters a unit price (before GST) for every item and the delivery time, or declines. It can revise its quote until the last date. **Quotes are sealed:** a supplier never sees another supplier's prices.
3. **Procurement** compares the quotes side by side (prices per item, total incl. 18% GST, delivery days, supplier rating; *Lowest* and *Fastest* are marked) and clicks **Award**. The PO is created with the winning prices and sent to that supplier at once; the others are told they were not selected. The RFQ can also be cancelled while open.
- Finance can view RFQs (read only). Every step is in the audit log.
- API: `GET/POST /api/rfqs`, `GET /api/rfqs/{id}`, `POST /api/rfqs/{id}/award/{quoteId}`, `POST /api/rfqs/{id}/cancel`; supplier `GET /api/supplier/quotes`, `POST /api/supplier/quotes/{id}`, `POST /api/supplier/quotes/{id}/decline`.

## Receipts

- **Delivery receipt** (requester, manager and staff): on the request's Journey, as soon as goods arrive. Shows PR, PO, supplier, delivered date, address, tracking and each item's ordered / received / returned quantities. No prices.
- **Payment receipt** (Finance, Procurement, Admin on *Payments*; the supplier on *Invoices*): for paid invoices. Shows the amount with GST split, method and UTR / cheque number.
Both open a printable page; *Save as PDF* downloads it.
