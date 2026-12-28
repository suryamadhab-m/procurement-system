# Milestone 4 Postman collection

`Milestone-4.postman_collection.json` runs the whole Milestone 4 flow against a running backend (68 requests):

0. **Sign in with email OTP:** Rahul, Anita, Vikram, Neha and the Apex and Zenith supplier logins sign in. Each code is read from Mailpit automatically.
1. **Request, approvals and automatic PO:** Rahul asks for 2 laptops (₹1,00,000), and Manager → Procurement → Finance approve. The system picks the supplier and creates and sends the PO. The supplier email shows in Mailpit.
2. **Supplier portal and live dashboard:** the chosen supplier accepts, starts processing, dispatches with a tracking number, then delivers 1 + 1 laptops. Vikram's live dashboard is checked after each stage (SENT, DISPATCHED, 50%, then off the list).
3. **Security checks:** no token or a forged token gets 401, a wrong password gets 401, wrong roles get 403, and another supplier gets 404 on this PO.
4. **OTP rules and password reset:** resend within 30 s is refused, a wrong code is refused, a used code can't be reused, forgot password works for unknown emails without giving a hint, and the reset works. The demo password is put back at the end.

## Before running

- Start the backend on `http://localhost:8080` with OTP on (the default), and Mailpit on `http://localhost:8025`. Docker: `docker compose up -d`. IntelliJ: `docker start mailpit` and run the app.
- Use the demo seed data from `data.sql`. Each run creates one new requisition and PO, so the collection can be run again on the same database.
- Every request is to a local address with `.demo.local` demo accounts only. No real passwords or keys are stored in the collection.

## Run

Postman → **Import** → choose the file → right-click the collection → **Run collection** → keep the order → **Run**.

If OTP is switched off (`OTP_ENABLED=false`), the Mailpit and code requests in folder 0 skip themselves. Folder 4 needs OTP on.

The chosen supplier is printed in the Postman console (normally Apex IT; Zenith is chosen only if Apex runs out of laptops).
