import { useCallback, useEffect, useState } from "react";
import { Download, FilePlus } from "lucide-react";
import { openReceipt } from "../lib/receipt";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import Dialog from "../components/ui/Dialog";
import StatusBadge from "../components/ui/StatusBadge";
import { useToast } from "../components/ui/toastContext";
import { formatDate, formatINR } from "../lib/format";
import { LoadingCard } from "../components/ui/Skeleton";

const INPUT = "mt-1 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber";
const today = () => new Date().toISOString().slice(0, 10);

// Supplier portal: send an invoice after delivery and follow its payment.
export default function SupplierInvoices() {
  const toast = useToast();
  const [invoices, setInvoices] = useState([]);
  const [billable, setBillable] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showNew, setShowNew] = useState(false);
  const [form, setForm] = useState({ poId: "", invoiceNumber: "", invoiceDate: today(), amount: "" });
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      const [mine, open] = await Promise.all([api.get("/supplier/invoices"), api.get("/supplier/invoices/billable")]);
      setInvoices(unwrap(mine) || []);
      setBillable(unwrap(open) || []);
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }, [toast]);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  const chosen = billable.find((b) => String(b.poId) === String(form.poId));

  const startNew = () => {
    const first = billable[0];
    setForm({
      poId: first ? String(first.poId) : "",
      invoiceNumber: "",
      invoiceDate: today(),
      amount: first ? String(first.remaining) : "",
    });
    setShowNew(true);
  };

  const choosePo = (poId) => {
    const row = billable.find((b) => String(b.poId) === poId);
    setForm({ ...form, poId, amount: row ? String(row.remaining) : "" });
  };

  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    try {
      await api.post("/supplier/invoices", {
        poId: Number(form.poId),
        invoiceNumber: form.invoiceNumber.trim(),
        invoiceDate: form.invoiceDate,
        amount: Number(form.amount),
      });
      toast("Invoice sent to Finance.");
      setShowNew(false);
      await load();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Invoices & payments"
        subtitle="After delivery, send your invoice here. Finance checks it against the order and the goods received, then pays it by the due date."
        actions={
          <Button icon={FilePlus} onClick={startNew} disabled={billable.length === 0}>
            Submit invoice
          </Button>
        }
      />

      {!loading && billable.length === 0 && (
        <div className="rounded-xl border border-line bg-white p-4 text-sm text-muted">
          Nothing to invoice right now. You can invoice an order once goods are delivered.
        </div>
      )}

      {loading ? (
        <LoadingCard label="Loading invoices" />
      ) : invoices.length > 0 && (
        <div className="overflow-x-auto rounded-xl border border-line bg-white">
          <table className="w-full min-w-[760px] border-collapse text-sm">
            <thead className="bg-[#FBF7EF] text-left text-xs text-muted">
              <tr>
                <th className="px-4 py-3 font-semibold">Invoice</th>
                <th className="px-4 py-3 font-semibold">PO</th>
                <th className="px-4 py-3 text-right font-semibold">Amount</th>
                <th className="px-4 py-3 font-semibold">Due</th>
                <th className="px-4 py-3 font-semibold">Status</th>
                <th className="px-4 py-3 font-semibold">Payment</th>
              </tr>
            </thead>
            <tbody>
              {invoices.map((invoice) => (
                <tr key={invoice.id} className="border-t border-line-soft align-top">
                  <td className="px-4 py-3">
                    <span className="block font-semibold text-ink">{invoice.invoiceNumber}</span>
                    <span className="text-xs text-muted">dated {formatDate(invoice.invoiceDate)}</span>
                  </td>
                  <td className="px-4 py-3 text-text">{invoice.poNumber}</td>
                  <td className="whitespace-nowrap px-4 py-3 text-right font-semibold text-ink">{formatINR(invoice.amount)}</td>
                  <td className="px-4 py-3 text-text">
                    {formatDate(invoice.dueDate)}
                    {invoice.overdue && <span className="mt-1 block text-xs font-semibold text-[#7A1F12]">Overdue</span>}
                  </td>
                  <td className="px-4 py-3">
                    <StatusBadge status={invoice.status} />
                    {invoice.status === "REJECTED" && invoice.reviewNote && (
                      <span className="mt-1 block max-w-[220px] text-xs text-muted">Reason: {invoice.reviewNote}</span>
                    )}
                  </td>
                  <td className="px-4 py-3 text-text">
                    {invoice.status === "PAID" ? (
                      <span className="flex flex-wrap items-center gap-2">
                        <span>{invoice.paymentMethod} · {invoice.paymentReference} · {formatDate(invoice.paidOn)}</span>
                        <button type="button" onClick={() => openReceipt(invoice)}
                          className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-line px-2.5 py-1 text-xs font-semibold text-ink hover:border-ink">
                          <Download size={13} aria-hidden="true" /> Receipt
                        </button>
                      </span>
                    ) : invoice.status === "APPROVED" ? "Approved, payment due" : "—"}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Dialog open={showNew} title="Submit an invoice" onClose={() => setShowNew(false)} width={540}>
        <form onSubmit={submit} className="space-y-4 text-sm">
          <label className="block">
            <span className="font-medium text-ink">Purchase order *</span>
            <select required value={form.poId} onChange={(e) => choosePo(e.target.value)} className={INPUT}>
              {billable.map((b) => (
                <option key={b.poId} value={b.poId}>
                  {b.poNumber} · left to invoice {formatINR(b.remaining)}
                </option>
              ))}
            </select>
            {chosen && (
              <span className="mt-1 block text-xs text-muted">
                Goods received {formatINR(chosen.receivedValue)} (with GST) · already invoiced {formatINR(chosen.invoiced)}
              </span>
            )}
          </label>
          <label className="block">
            <span className="font-medium text-ink">Your invoice number *</span>
            <input
              required
              value={form.invoiceNumber}
              onChange={(e) => setForm({ ...form, invoiceNumber: e.target.value })}
              maxLength={50}
              placeholder="e.g. APX/2026/0145"
              className={INPUT}
            />
          </label>
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block">
              <span className="font-medium text-ink">Invoice date *</span>
              <input
                type="date"
                required
                value={form.invoiceDate}
                max={today()}
                onChange={(e) => setForm({ ...form, invoiceDate: e.target.value })}
                className={INPUT}
              />
            </label>
            <label className="block">
              <span className="font-medium text-ink">Amount incl. GST (₹) *</span>
              <input
                type="number"
                required
                min="0.01"
                step="0.01"
                max={chosen?.remaining}
                value={form.amount}
                onChange={(e) => setForm({ ...form, amount: e.target.value })}
                className={INPUT}
              />
            </label>
          </div>
          <p className="m-0 text-xs text-muted">Payment is due as per the order's payment terms (e.g. NET 30 = 30 days after the invoice date).</p>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setShowNew(false)}>Cancel</Button>
            <Button type="submit" loading={saving}>Send to Finance</Button>
          </div>
        </form>
      </Dialog>
    </div>
  );
}
