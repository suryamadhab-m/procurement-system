// Payment receipt for a paid invoice: opens a clean printable page in a new tab and the print dialog,
// where "Save as PDF" downloads it. Used by Finance (Payments) and by the supplier (Invoices).
import { formatDate, formatINR } from "./format";

const LOGO = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 40 40" width="44" height="44" aria-hidden="true">
<rect width="40" height="40" rx="10" fill="#E9A23B"/>
<path d="M20 7.5 L31.5 13.5 L20 19.5 L8.5 13.5 Z" fill="#FFF6E6" stroke="#0F1A2B" stroke-width="1.6" stroke-linejoin="round"/>
<path d="M8.5 13.5 L20 19.5 L20 32.5 L8.5 26.5 Z" fill="#0F1A2B" stroke="#0F1A2B" stroke-width="1.6" stroke-linejoin="round"/>
<path d="M20 19.5 L31.5 13.5 L31.5 26.5 L20 32.5 Z" fill="#1C2A40" stroke="#0F1A2B" stroke-width="1.6" stroke-linejoin="round"/>
<path d="M22.8 24.2 L25.2 26.4 L29 20.6" fill="none" stroke="#E9A23B" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>
</svg>`;

const METHOD = { NEFT: "NEFT bank transfer", RTGS: "RTGS bank transfer", IMPS: "IMPS bank transfer", CHEQUE: "Cheque" };

function esc(value) {
  return String(value ?? "—").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

export function receiptNumber(invoice) {
  const year = invoice.paidOn ? String(invoice.paidOn).slice(0, 4) : new Date().getFullYear();
  return `RCPT-${year}-${String(invoice.id).padStart(5, "0")}`;
}

export function openReceipt(invoice) {
  const win = window.open("", "_blank");
  if (!win) {
    window.alert("Allow pop-ups for this site to download the receipt.");
    return;
  }
  const amount = Number(invoice.amount || 0);
  const taxable = amount / 1.18;
  const gst = amount - taxable;
  const reference = invoice.paymentMethod === "CHEQUE" ? "Cheque number" : "Transaction reference (UTR)";
  const rows = [
    ["Supplier", `${invoice.supplierName} (${invoice.supplierCode})`],
    ["Purchase order", invoice.poNumber],
    ["Supplier invoice no.", invoice.invoiceNumber],
    ["Invoice date", formatDate(invoice.invoiceDate)],
    ["Payment method", METHOD[invoice.paymentMethod] ?? invoice.paymentMethod],
    [reference, invoice.paymentReference],
    ["Paid on", formatDate(invoice.paidOn)],
  ];

  win.document.write(`<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<title>${esc(receiptNumber(invoice))} · Payment receipt</title>
<style>
  * { box-sizing: border-box; }
  body { margin: 0; background: #F4F1EA; font-family: "Segoe UI", system-ui, sans-serif; color: #1F2733; }
  .page { max-width: 720px; margin: 32px auto; background: #fff; border-radius: 16px; padding: 40px 44px; box-shadow: 0 10px 30px -18px rgba(15,26,43,.35); }
  header { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; border-bottom: 2px solid #0F1A2B; padding-bottom: 18px; }
  .brand { display: flex; gap: 12px; align-items: center; }
  .brand b { display: block; font-size: 18px; color: #0F1A2B; }
  .brand span { font-size: 13px; color: #6B7280; }
  h1 { margin: 0; font-size: 22px; color: #0F1A2B; text-align: right; }
  .no { margin-top: 4px; text-align: right; font-size: 13px; color: #6B7280; }
  .paid { display: inline-block; margin-top: 8px; padding: 4px 12px; border-radius: 999px; background: #DCEFE3; color: #14532D; font-weight: 700; font-size: 12px; letter-spacing: .06em; }
  .amount { margin: 28px 0 8px; padding: 18px 20px; border-radius: 12px; background: #0F1A2B; color: #fff; display: flex; justify-content: space-between; align-items: center; }
  .amount small { color: #C9D1DD; font-size: 13px; }
  .amount strong { font-size: 26px; }
  .split { display: flex; justify-content: flex-end; gap: 24px; font-size: 13px; color: #6B7280; margin-bottom: 22px; }
  table { width: 100%; border-collapse: collapse; font-size: 14px; }
  td { padding: 10px 0; border-bottom: 1px solid #ECE7DC; vertical-align: top; }
  td:first-child { color: #6B7280; width: 42%; }
  td:last-child { font-weight: 600; color: #0F1A2B; }
  footer { margin-top: 28px; font-size: 12px; color: #6B7280; line-height: 1.6; }
  .actions { text-align: center; margin: 0 0 32px; }
  button { font: inherit; font-weight: 600; padding: 10px 18px; border-radius: 10px; border: 0; background: #0F1A2B; color: #fff; cursor: pointer; }
  @media print { body { background: #fff; } .page { margin: 0; box-shadow: none; border-radius: 0; } .actions { display: none; } }
</style></head>
<body>
  <div class="page">
    <header>
      <div class="brand">${LOGO}<div><b>Enterprise Procurement System</b><span>Finance department</span></div></div>
      <div><h1>Payment receipt</h1><div class="no">${esc(receiptNumber(invoice))}</div><div style="text-align:right"><span class="paid">PAID</span></div></div>
    </header>
    <div class="amount"><small>Amount paid (incl. GST)</small><strong>${esc(formatINR(amount))}</strong></div>
    <div class="split"><span>Taxable value ${esc(formatINR(taxable))}</span><span>GST @ 18% ${esc(formatINR(gst))}</span></div>
    <table>${rows.map(([k, v]) => `<tr><td>${esc(k)}</td><td>${esc(v)}</td></tr>`).join("")}</table>
    <footer>
      This receipt confirms that the payment above was recorded by Finance against the supplier's invoice,
      after checking it against the goods received on the purchase order.<br>
      Generated on ${esc(formatDate(new Date().toISOString().slice(0, 10)))} · Demo data only.
    </footer>
  </div>
  <div class="actions"><button onclick="window.print()">Download / print (Save as PDF)</button></div>
  <script>setTimeout(function () { window.print(); }, 300);</script>
</body></html>`);
  win.document.close();
}


// Delivery receipt (goods received note) for the person who asked for the goods.
// Built from the request's journey: PR, PO, supplier, items ordered / received / returned. No prices.
export function openDeliveryReceipt(journey) {
  const d = journey?.delivery;
  if (!d) return;
  const win = window.open("", "_blank");
  if (!win) {
    window.alert("Allow pop-ups for this site to download the receipt.");
    return;
  }
  const qty = (n) => {
    const v = Number(n || 0);
    return Number.isInteger(v) ? String(v) : v.toFixed(2);
  };
  const number = `DR-${String(journey.poNumber || d.poNumber).replace(/^PO-/, "")}`;
  const anyReturned = d.items.some((i) => Number(i.returned) > 0);
  const rows = d.items.map((i) => `<tr>
      <td>${esc(i.itemName)}</td>
      <td class="n">${esc(qty(i.ordered))} ${esc(i.unit)}</td>
      <td class="n"><b>${esc(qty(i.received))} ${esc(i.unit)}</b></td>
      <td class="n">${Number(i.returned) > 0 ? `${esc(qty(i.returned))} ${esc(i.unit)}` : "—"}</td>
    </tr>`).join("");
  const facts = [
    ["Request", `${journey.prNumber}`],
    ["Purchase order", d.poNumber],
    ["Supplier", d.supplierName],
    ["Delivered on", d.deliveredAt ? formatDate(d.deliveredAt) : "In parts — not complete yet"],
    ["Delivered to", d.deliveryAddress],
    ["Tracking reference", d.trackingReference],
  ];

  win.document.write(`<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<title>${esc(number)} · Delivery receipt</title>
<style>
  * { box-sizing: border-box; }
  body { margin: 0; background: #F4F1EA; font-family: "Segoe UI", system-ui, sans-serif; color: #1F2733; }
  .page { max-width: 720px; margin: 32px auto; background: #fff; border-radius: 16px; padding: 40px 44px; box-shadow: 0 10px 30px -18px rgba(15,26,43,.35); }
  header { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; border-bottom: 2px solid #0F1A2B; padding-bottom: 18px; }
  .brand { display: flex; gap: 12px; align-items: center; }
  .brand b { display: block; font-size: 18px; color: #0F1A2B; }
  .brand span { font-size: 13px; color: #6B7280; }
  h1 { margin: 0; font-size: 22px; color: #0F1A2B; text-align: right; }
  .no { margin-top: 4px; text-align: right; font-size: 13px; color: #6B7280; }
  .tag { display: inline-block; margin-top: 8px; padding: 4px 12px; border-radius: 999px; font-weight: 700; font-size: 12px; letter-spacing: .06em; }
  .ok { background: #DCEFE3; color: #14532D; }
  .part { background: #FCEFD9; color: #8A5410; }
  table { width: 100%; border-collapse: collapse; font-size: 14px; }
  .facts { margin-top: 22px; }
  .facts td { padding: 9px 0; border-bottom: 1px solid #ECE7DC; }
  .facts td:first-child { color: #6B7280; width: 38%; }
  .facts td:last-child { font-weight: 600; color: #0F1A2B; }
  h2 { font-size: 15px; margin: 28px 0 8px; color: #0F1A2B; }
  .items th { text-align: left; font-size: 12px; text-transform: uppercase; letter-spacing: .05em; color: #6B7280; padding: 8px 0; border-bottom: 2px solid #ECE7DC; }
  .items td { padding: 10px 0; border-bottom: 1px solid #ECE7DC; }
  .items .n { text-align: right; }
  footer { margin-top: 28px; font-size: 12px; color: #6B7280; line-height: 1.6; }
  .actions { text-align: center; margin: 0 0 32px; }
  button { font: inherit; font-weight: 600; padding: 10px 18px; border-radius: 10px; border: 0; background: #0F1A2B; color: #fff; cursor: pointer; }
  @media print { body { background: #fff; } .page { margin: 0; box-shadow: none; border-radius: 0; } .actions { display: none; } }
</style></head>
<body>
  <div class="page">
    <header>
      <div class="brand">${LOGO}<div><b>Enterprise Procurement System</b><span>Goods received</span></div></div>
      <div><h1>Delivery receipt</h1><div class="no">${esc(number)}</div>
        <div style="text-align:right"><span class="tag ${d.complete ? "ok" : "part"}">${d.complete ? "DELIVERED" : "PARTLY DELIVERED"}</span></div></div>
    </header>
    <table class="facts">${facts.map(([k, v]) => `<tr><td>${esc(k)}</td><td>${esc(v)}</td></tr>`).join("")}</table>
    <h2>Items</h2>
    <table class="items">
      <thead><tr><th>Item</th><th class="n">Ordered</th><th class="n">Received</th><th class="n">Returned</th></tr></thead>
      <tbody>${rows}</tbody>
    </table>
    <footer>
      ${anyReturned ? "Returned items were rejected at inspection and sent back to the supplier (replacement or credit note).<br>" : ""}
      This receipt confirms the goods received against ${esc(journey.prNumber)}. Generated on ${esc(formatDate(new Date().toISOString().slice(0, 10)))} · Demo data only.
    </footer>
  </div>
  <div class="actions"><button onclick="window.print()">Download / print (Save as PDF)</button></div>
  <script>setTimeout(function () { window.print(); }, 300);</script>
</body></html>`);
  win.document.close();
}
