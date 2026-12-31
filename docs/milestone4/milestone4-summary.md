# 📊 Milestone 4 Summary Report

> **Project:** Enterprise Procurement System
> **Milestone 4:** Automation, Supplier Portal, Security and Deployment
> **Context:** Infosys Springboard Internship × Vidzai Digital
> **Prepared by:** Surya (team lead), for the Milestone 4 team
> **Status:** Implementation complete; final verification in progress

---

## 📑 Table of Contents

1. [Executive summary](#1--executive-summary)
2. [Milestone objectives and the expected flow](#2--milestone-objectives-and-the-expected-flow)
3. [Team responsibilities](#3--team-responsibilities)
4. [How the automatic flow works](#4--how-the-automatic-flow-works)
5. [Major modules](#5--major-modules)
6. [Security](#6--security)
7. [Deployment](#7--deployment)
8. [Testing and verification](#8--testing-and-verification)
9. [Documentation](#9--documentation)
10. [Known limits and next steps](#10--known-limits-and-next-steps)
11. [Conclusion](#11--conclusion)

---

## 1. 🎯 Executive summary

Milestone 4 turns the procurement workflow into an **automatic, end-to-end process**. Once a requisition gets its final approval, the system **chooses the best supplier, creates the purchase order, sends it and notifies the supplier** without anyone creating the PO by hand. Suppliers now have **their own portal**. They accept the order, report processing and dispatch, and record deliveries, and every step shows up on a **live dashboard** for the procurement team.

The milestone also replaces the demo `X-User-Id` header with **real sign-in**: JWT tokens, an **email OTP** step and **forgot password**, plus **role-based access** on every API. The whole system (MySQL, demo mail server, backend and frontend) now starts with **one Docker Compose command**.

---

## 2. 🏁 Milestone objectives and the expected flow

| # | Mentor's expected step | Delivered |
|:---:|---|:---:|
| 1 | Employee raises a purchase requisition | ✅ With item suggestions from the supplier catalog |
| 2 | Approvals | ✅ Manager → Procurement → Finance (≥ ₹1,00,000 or budget short) |
| 3 | Automatic PO generation | ✅ Created and sent on the final approval |
| 4 | Automatic supplier selection (stock, price, performance, ratings) | ✅ Weighted score, stock-checked |
| 5 | Automatic supplier notification (email / portal) | ✅ Email + portal notice |
| 6 | Supplier portal statuses: accepted, processing, dispatched, partially delivered, delivered | ✅ All five |
| 7 | Live dashboard | ✅ Refreshes every 15 seconds |

Additional objectives: JWT sign-in with email OTP and password reset, role-based API security, Docker deployment, a full Postman run and updated documentation.

---

## 3. 👥 Team responsibilities

| Member | Backend | Frontend / other |
|---|---|---|
| **Surya** | JWT security core, email OTP and password-reset backend, automatic PO generation (approval event, listener, `createAutomatic`), Docker deployment | UI fixes (sign-in, approvals, dashboard fit), integration, reviews and merging, Postman M4 collection, live-orders tests, M4 documentation |
| **Shahiti** | Supplier selection scoring, supplier catalog API, PO processing / dispatch / delivery lifecycle, role-based security on the controllers | "Automatic supplier selection" panel, Auto badge, supplier catalog tab, security and OTP integration tests |
| **Teja** | Supplier order actions API (view, accept, processing, dispatch, deliveries) with supplier ownership checks | JWT sign-in screen with OTP and resend, Forgot password page, supplier portal (orders, order detail, catalog, separate supplier menu), docs |
| **Amar** | Mail routing (Mailpit / Gmail), OTP and supplier notification emails, live-orders API | Live dashboard panel, item suggestions on New requisition, first Postman draft |

---

## 4. ⚙️ How the automatic flow works

```
Employee raises PR ─► Manager ─► Procurement ─► Finance (if needed)
                                                    │ final approval saved
                                                    ▼
                            RequisitionApprovedEvent (after commit)
                                                    ▼
                    Supplier selection: only suppliers with enough stock,
                    score = 40% price + 30% rating + 20% on-time + 10% delivery time
                                                    ▼
             PO created at catalog prices + 18% GST, expected date = today + lead time,
             status SENT, stock reserved, requisition CONVERTED_TO_PO
                                                    ▼
                    PoSentEvent ─► supplier email (Mailpit in the demo) + portal notice
                                                    ▼
      Supplier portal: Accept ─► Processing ─► Dispatch (tracking no.) ─► Partial / full delivery
                                                    ▼
                    Live dashboard + notifications to Procurement and the requester
```

**Worked example (demo data):** for 5 laptops, Apex IT scores 86.31 and Zenith 83.74, so Apex wins. The PO is ₹2,60,000 + ₹46,800 GST = **₹3,06,800**, due 5 days later. For 10 laptops only Apex qualifies, because Zenith has 8 in stock.

If no supplier has enough stock, no PO is created. Procurement gets a **"Choose a supplier"** notification and creates the PO by hand. A failure in the automatic step never undoes the approval.

---

## 5. 🧩 Major modules

| Module | Main parts |
|---|---|
| Sign-in and OTP | `AuthController`, `AuthService`, `OtpService`, `JwtService`, `JwtAuthFilter`, `@CurrentUser` |
| Mail | `MailRouter` (`.demo.local` → Mailpit; real addresses only if Gmail settings are given), `OtpMailService`, `SupplierNotificationService` |
| Automation | `ApprovalEngineService` (publishes the event), `AutoPurchaseOrderListener`, `AutoPurchaseOrderService`, `SupplierSelectionService`, `PurchaseOrderService.createAutomatic` |
| Catalog | `supplier_products` table, `CatalogController`, `SupplierPortalController` |
| Supplier portal | `SupplierOrdersController`, `SupplierOrdersService`, `PurchaseOrderLifecycleService`; React pages My orders, Order detail, My catalog |
| Live dashboard | `GET /api/dashboard/live-orders`; React `LiveOrders` panel |
| Database | 3 new tables (`supplier_products`, `supplier_users`, `otp_codes`, 22 in total); new PO fields for auto-generation, score, note, dispatch and tracking; new statuses `PROCESSING`, `DISPATCHED` |

API details: [api.md](api.md).

---

## 6. 🔐 Security

- **JWT** sign-in (8-hour token, BCrypt passwords). The user is reloaded from the database on every request, so a deactivated user or a changed role takes effect at once.
- **Email OTP:** 6 digits, BCrypt-hashed, 5-minute expiry, 5 tries, single use, 30-second resend cooldown. Can be switched off with `OTP_ENABLED=false`.
- **Forgot password** answers the same for unknown emails, so it doesn't reveal which accounts exist.
- **Role checks** on every controller (`@PreAuthorize`) and again in the services. A supplier sees only its own orders and catalog; another supplier's PO gives `404`.
- **Secrets** (DB password, JWT secret, Gmail app password) are only in environment variables or a git-ignored `.env`, never in the repository. All demo data is fake (`.demo.local`).

Details: [security.md](security.md).

---

## 7. 🐳 Deployment

`docker compose up -d --build` starts four containers: MySQL 8.4, Mailpit, the Spring Boot backend (prod profile) and the React frontend on nginx at <http://localhost:3000>. Settings come from `.env`, copied from `.env.example`. Details: [deployment.md](deployment.md).

---

## 8. 🧪 Testing and verification

| Item | Status |
|---|:---:|
| Postman M4 collection: OTP sign-in for 6 users → 3 approvals → auto PO → supplier email → accept, process, dispatch, 2 deliveries → live dashboard at each stage → security checks → OTP rules and password reset | 🟢 **107/107 passed** (28 Dec 2026) → [run summary](../../postman/results/m4-run-summary.png) |
| `LiveOrdersControllerTest`: 0% → 40% progress, delivered POs leave the list, late flag, manager sees own department only, 403 / 401 | 🟢 7/7 passed |
| Automatic PO in the browser: final approval → PO Sent with Apex, supplier email in Mailpit, visible in Apex's portal | 🟢 Checked |
| Unit and integration tests for supplier selection, automatic PO, mail routing, OTP mail, supplier orders, lifecycle, auth and role security | 🟢 In the JUnit suite |
| OTP integration tests and the supplier-isolation test (PR #63) | 🟢 Merged, in the JUnit suite |
| Full JUnit run on `main` after the final merge | 🟢 Done (31 Dec 2026) |
| Browser click-through of the supplier portal and live dashboard together | 🟢 Done |
| Fresh Docker run (`docker compose down -v` → `up --build`) with the full demo | 🟢 Done |

> [!CAUTION]
> Items marked pending have not yet been recorded as tested against the final merged application.

---

## 9. 📚 Documentation

| Document | Content |
|---|---|
| [user-guide.md](user-guide.md) | How each role uses the system, demo logins, 5-minute demo |
| [api.md](api.md) | Milestone 4 endpoints, bodies and role rules |
| [automation.md](automation.md) | Approval → supplier selection → PO → notification |
| [supplier-portal.md](supplier-portal.md) | Supplier orders and catalog |
| [security.md](security.md) | Sign-in, OTP, roles, secrets, tests |
| [frontend-auth.md](frontend-auth.md) | Sign-in screens in React |
| [deployment.md](deployment.md) | Docker setup and commands |
| [Postman M4](../../postman/m4/README.md) | How to run the 68-request collection |

---

## 10. 🧭 Known limits and next steps

- Emails go to **Mailpit** in the demo. Real delivery through Gmail works only when the Gmail settings are given as environment variables.
- Supplier ratings and on-time figures come from earlier evaluations. A supplier with no rating counts as 3/5, and one with no evaluations as 60/100 for on-time delivery.
- The live dashboard refreshes by polling every 15 seconds. WebSockets could push changes instantly later.
- Stock reserved for a PO is not given back automatically if the PO is cancelled.

---

## 11. ✅ Conclusion

Milestone 4 completes the procure-to-deliver cycle: a request raised by an employee is approved, turned into a purchase order with the best supplier, sent, fulfilled through the supplier portal and followed live on the dashboard, all behind real sign-in with OTP and role checks, and deployable with one command.
