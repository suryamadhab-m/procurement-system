# User guide (Milestone 4)

How each person uses the Enterprise Procurement System, from raising a request to receiving the goods. All names, emails and suppliers are fake demo data.

---

## 1. Open the app

| | Address |
|---|---|
| With Docker (`docker compose up -d`) | <http://localhost:3000> |
| Development (`npm run dev` in `frontend/`) | <http://localhost:5173> |
| Demo inbox (Mailpit) | <http://localhost:8025> |

## 2. Sign in

1. Enter your email and password. All demo accounts use **`Demo@123`**.
2. A 6-digit code is emailed to you. In the demo, open **Mailpit** (<http://localhost:8025>) and copy the code from the newest email.
3. Enter the code. It is valid for 5 minutes. **Resend code** works after 30 seconds.

**Forgot password?** On the sign-in page, click **Forgot password?**, enter your email, then enter the emailed code and a new password (at least 8 characters, with a letter and a digit).

| Person | Email | Role |
|---|---|---|
| Rahul Sharma | `rahul.sharma@demo.local` | Employee (IT) |
| Anita Rao | `anita.rao@demo.local` | Manager (IT) |
| Vikram Das | `vikram.das@demo.local` | Procurement officer |
| Neha Gupta | `neha.gupta@demo.local` | Finance |
| System Admin | `admin@demo.local` | Admin |
| Sanjay Mohanty (Apex IT) | `sales@apexit.demo.local` | Supplier |
| Rekha Swain (Kalinga Office Mart) | `orders@kalingaoffice.demo.local` | Supplier |
| Rohit Panda (Zenith) | `sales@zenith.demo.local` | Supplier |

Staff land on the **Dashboard**. Suppliers land on **My orders** and see only the supplier portal.

---

## 3. Employee: raise a request (Rahul)

1. **Requisitions → New requisition.**
2. Pick a **category**. Item names from the supplier catalog are suggested as you type.
3. Enter quantity and estimated price, then **Save** and **Submit**.
4. Follow the status on the requisition: *Pending manager → Pending procurement → Pending finance → Converted to PO*.
5. You get a notification (bell icon) when the PO is dispatched and when goods arrive.

## 4. Approvers: approve (Anita, Vikram, Neha)

1. **Approvals** shows the requests waiting for you. Click a row to see the details.
2. **Approve**, **Reject** or **Return**. Reject and Return need a comment.
3. The chain is Manager → Procurement → Finance. Finance is needed for ₹1,00,000 or more, or when the department budget is short.

When the **last** approval is given, the system creates the purchase order by itself. Nobody has to create it by hand.

## 5. Procurement: watch the orders (Vikram)

- **Purchase orders:** automatic POs have a blue **Auto** badge.
- **Open a PO** to see the **Automatic supplier selection** panel: the total score and the bars for price, rating, on-time delivery and delivery time, and why that supplier won.
- **Dashboard → Live orders:** every open PO with its status, delivery progress bar and a red **Late** badge when the expected date has passed. It refreshes every 15 seconds.
- **Suppliers → Catalog:** add or edit each supplier's items, prices, stock and lead times. The automatic selection uses this catalog.
- If no supplier has enough stock, you get a **"Choose a supplier"** notification. Then create the PO by hand from **Purchase orders → New**.

## 6. Supplier: handle the order (e.g. Apex IT)

1. You get an email (in Mailpit for the demo) and a portal notice for each new PO.
2. **My orders → open the PO**, then move it forward with the buttons:
   - **Accept order**
   - **Start processing**
   - **Mark dispatched**: enter the tracking number (e.g. `TRK123`)
   - **Record delivery**: enter the quantity delivered. A part delivery shows *Partially delivered*; the full quantity shows *Delivered*.
3. **My catalog:** keep your prices, stock and lead times up to date. You only see and edit your own items.

Each step updates the live dashboard and notifies the procurement team.

## 7. Finance and Admin

- **Finance (Neha):** final approval for large requests, reports, audit log, live orders.
- **Admin:** everything above, plus user and role management.

---

## 8. Quick demo (about 5 minutes)

1. Rahul: request **2 laptops** at ₹50,000 each → Submit.
2. Anita → Vikram → Neha: approve in turn.
3. Vikram: open **Purchase orders**. The new PO says **Auto, Sent**, and the panel shows why the supplier was chosen.
4. Mailpit: the supplier's PO email is there.
5. Apex (`sales@apexit.demo.local`): Accept order → Start processing → Mark dispatched → Record delivery 1, then 1.
6. Vikram's **Live orders** follows it: Sent → Dispatched → 50% → off the list when delivered.

## 9. Common problems

| Problem | Fix |
|---|---|
| No code arrives | Open Mailpit at <http://localhost:8025>. If it doesn't load, run `docker start mailpit` |
| "Wrong or expired code" | The code is older than 5 minutes or was already used. Sign in again |
| "Wait 30 seconds before asking again" | Wait for the countdown, then click Resend |
| No PO after the last approval | Check the notifications: "Choose a supplier" means no supplier had enough stock. Restart the backend after pulling new code |
| A page says you are not allowed | That role can't use the page. Sign in with the right account |
