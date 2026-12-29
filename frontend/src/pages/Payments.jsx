import { useCallback, useEffect, useMemo, useState } from "react";
import { CircleCheck, CircleX, Download, IndianRupee } from "lucide-react";
import { openReceipt } from "../lib/receipt";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import Dialog from "../components/ui/Dialog";
import StatusBadge from "../components/ui/StatusBadge";
import FilterChips from "../components/ui/FilterChips";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import { formatDate, formatINR } from "../lib/format";
import { LoadingCard } from "../components/ui/Skeleton";

const FILTERS = [
  { value: "SUBMITTED", label: "To check" },
  { value: "APPROVED", label: "To pay" },
  { value: "PAID", label: "Paid" },
  { value: "REJECTED", label: "Rejected" },
  { value: "ALL", label: "All" },
];
const METHODS = ["NEFT", "RTGS", "IMPS", "CHEQUE"];
const INPUT = "mt-1 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber";
const today = () => new Date().toISOString().slice(0, 10);

// Finance: check supplier invoices against the PO and goods received, approve, then record the payment.
export default function Payments() {
  const toast = useToast();
  const me = useCurrentUser();
  const canAct = Boolean(me?.roles?.some((r) => r === "FINANCE" || r === "ADMIN"));

  const [invoices, setInvoices] = useState([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState("SUBMITTED");
  const [dialog, setDialog] = useState(null); // { invoice, action: "approve" | "reject" | "pay" }
  const [note, setNote] = useState("");
  const [payment, setPayment] = useState({ method: "NEFT", reference: "", paidOn: today() });
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      setInvoices(unwrap(await api.get("/invoices")) || []);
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

  const sum = (status) => invoices.filter((i) => i.status === status).reduce((t, i) => t + Number(i.amount), 0);
  const overdue = invoices.filter((i) => i.overdue);
  const shown = useMemo(
    () => (filter === "ALL" ? invoices : invoices.filter((i) => i.status === filter)),
    [invoices, filter]
  );

  const open = (invoice, action) => {
    setNote("");
    setPayment({ method: "NEFT", reference: "", paidOn: today() });
    setDialog({ invoice, action });
  };

  const confirm = async () => {
    const { invoice, action } = dialog;
    if (action === "reject" && !note.trim()) {
      toast("Please write why the invoice is rejected.", "error");
      return;
    }
    if (action === "pay" && !payment.reference.trim()) {
      toast("Enter the transaction or cheque reference.", "error");
      return;
    }
    setSaving(true);
    try {
      const body = action === "pay" ? { ...payment, reference: payment.reference.trim() } : { note: note.trim() || null };
      await api.post(`/invoices/${invoice.id}/${action}`, body);
      toast({ approve: "Invoice approved for payment.", reject: "Invoice rejected.", pay: "Payment recorded." }[action]);
      setDialog(null);
      await load();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const matchOk = (invoice) => Number(invoice.amount) <= Number(invoice.receivedValue) + 0.01;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Invoices & payments"
        subtitle="Suppliers send invoices after delivery. Finance checks them against the PO and goods received, approves, and records the payment."
      />

      <div className="grid gap-4 sm:grid-cols-3">
        {[
          { label: "To check", value: sum("SUBMITTED"), count: invoices.filter((i) => i.status === "SUBMITTED").length },
          { label: "Approved, to pay", value: sum("APPROVED"), count: invoices.filter((i) => i.status === "APPROVED").length },
          { label: "Overdue", value: overdue.reduce((t, i) => t + Number(i.amount), 0), count: overdue.length, alert: overdue.length > 0 },
        ].map((card) => (
          <div key={card.label} className={`rounded-xl border bg-white p-4 ${card.alert ? "border-red-200" : "border-line"}`}>
            <div className="text-xs text-muted">{card.label}</div>
            <div className={`mt-1 whitespace-nowrap font-display text-2xl font-bold ${card.alert ? "text-[#7A1F12]" : "text-ink"}`}>
              {formatINR(card.value, 0)}
            </div>
            <div className="text-xs text-muted">{card.count} invoice(s)</div>
          </div>
        ))}
      </div>

      <FilterChips
        options={FILTERS.map((f) => ({
          ...f,
          count: f.value === "ALL" ? invoices.length : invoices.filter((i) => i.status === f.value).length,
        }))}
        value={filter}
        onChange={setFilter}
      />

      {loading ? (
        <LoadingCard label="Loading invoices" />
      ) : shown.length === 0 ? (
        <div className="rounded-xl border border-line bg-white p-6 text-sm text-muted">No invoices here.</div>
      ) : (
        <div className="overflow-x-auto rounded-xl border border-line bg-white">
          <table className="w-full min-w-[860px] border-collapse text-sm">
            <thead className="bg-[#FBF7EF] text-left text-xs text-muted">
              <tr>
                <th className="px-4 py-3 font-semibold">Invoice</th>
                <th className="px-4 py-3 font-semibold">Supplier</th>
                <th className="px-4 py-3 font-semibold">PO</th>
                <th className="px-4 py-3 text-right font-semibold">Amount</th>
                <th className="px-4 py-3 font-semibold">Due</th>
                <th className="px-4 py-3 font-semibold">Status</th>
                <th className="px-4 py-3 text-right font-semibold">Action</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((invoice) => (
                <tr key={invoice.id} className="border-t border-line-soft align-top">
                  <td className="px-4 py-3">
                    <span className="block font-semibold text-ink">{invoice.invoiceNumber}</span>
                    <span className="text-xs text-muted">dated {formatDate(invoice.invoiceDate)}</span>
                  </td>
                  <td className="px-4 py-3 text-text">{invoice.supplierName}</td>
                  <td className="px-4 py-3 text-text">{invoice.poNumber}</td>
                  <td className="whitespace-nowrap px-4 py-3 text-right font-semibold text-ink">{formatINR(invoice.amount)}</td>
                  <td className="px-4 py-3 text-text">
                    {formatDate(invoice.dueDate)}
                    {invoice.overdue && <span className="mt-1 block text-xs font-semibold text-[#7A1F12]">Overdue</span>}
                  </td>
                  <td className="px-4 py-3">
                    <StatusBadge status={invoice.status} />
                    {invoice.status === "PAID" && (
                      <span className="mt-1 block text-xs text-muted">
                        {invoice.paymentMethod} · {invoice.paymentReference} · {formatDate(invoice.paidOn)}
                      </span>
                    )}
                    {invoice.status === "REJECTED" && invoice.reviewNote && (
                      <span className="mt-1 block max-w-[220px] text-xs text-muted">{invoice.reviewNote}</span>
                    )}
                  </td>
                  <td className="px-4 py-3 text-right">
                    {canAct && invoice.status === "SUBMITTED" && (
                      <div className="flex justify-end gap-2">
                        <Button variant="secondary" className="h-9" icon={CircleX} onClick={() => open(invoice, "reject")}>Reject</Button>
                        <Button className="h-9" icon={CircleCheck} onClick={() => open(invoice, "approve")}>Check & approve</Button>
                      </div>
                    )}
                    {canAct && invoice.status === "APPROVED" && (
                      <Button variant="success" className="h-9" icon={IndianRupee} onClick={() => open(invoice, "pay")}>Record payment</Button>
                    )}
                    {invoice.status === "PAID" && (
                      <Button variant="secondary" className="h-9" icon={Download} onClick={() => openReceipt(invoice)}>Receipt</Button>
                    )}
                    {invoice.status !== "PAID" && (!canAct || invoice.status === "REJECTED") && <span className="text-xs text-muted">—</span>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Dialog
        open={Boolean(dialog)}
        title={{ approve: "Check and approve invoice", reject: "Reject invoice", pay: "Record payment" }[dialog?.action] ?? ""}
        onClose={() => setDialog(null)}
        width={540}
        footer={
          <>
            <Button variant="secondary" onClick={() => setDialog(null)}>Cancel</Button>
            <Button
              variant={dialog?.action === "reject" ? "danger" : dialog?.action === "pay" ? "success" : "primary"}
              loading={saving}
              disabled={dialog?.action === "approve" && !matchOk(dialog.invoice)}
              onClick={confirm}
            >
              {{ approve: "Approve for payment", reject: "Reject invoice", pay: "Mark as paid" }[dialog?.action]}
            </Button>
          </>
        }
      >
        {dialog && (
          <div className="space-y-4 text-sm text-text">
            <p className="m-0">
              <b className="text-ink">{dialog.invoice.invoiceNumber}</b> from {dialog.invoice.supplierName} for {dialog.invoice.poNumber}
            </p>

            {dialog.action === "approve" && (
              <div className="rounded-lg border border-line">
                {[
                  ["PO total", dialog.invoice.poTotal],
                  ["Goods received (with GST)", dialog.invoice.receivedValue],
                  ["This invoice", dialog.invoice.amount],
                ].map(([label, value]) => (
                  <div key={label} className="flex justify-between border-b border-line-soft px-3 py-2 last:border-b-0">
                    <span className="text-muted">{label}</span>
                    <span className="font-semibold text-ink">{formatINR(value)}</span>
                  </div>
                ))}
                <div className={`px-3 py-2 text-xs font-semibold ${matchOk(dialog.invoice) ? "text-[#14532D]" : "text-[#7A1F12]"}`}>
                  {matchOk(dialog.invoice)
                    ? "✓ Matches: the invoice is within the value of goods received."
                    : "✗ Does not match: the invoice is more than the goods received. Reject it."}
                </div>
              </div>
            )}

            {dialog.action !== "pay" && (
              <label className="block">
                <span className="font-medium text-ink">Note {dialog.action === "reject" ? "*" : "(optional)"}</span>
                <textarea
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  rows={3}
                  maxLength={500}
                  className="mt-1 w-full rounded-lg border border-line p-3 outline-none focus:border-amber"
                />
              </label>
            )}

            {dialog.action === "pay" && (
              <>
                <p className="m-0 text-muted">
                  Amount: <b className="text-ink">{formatINR(dialog.invoice.amount)}</b>, due {formatDate(dialog.invoice.dueDate)}.
                  Make the transfer in the bank, then record it here.
                </p>
                <label className="block">
                  <span className="font-medium text-ink">Payment method *</span>
                  <select value={payment.method} onChange={(e) => setPayment({ ...payment, method: e.target.value })} className={INPUT}>
                    {METHODS.map((m) => <option key={m} value={m}>{m === "CHEQUE" ? "Cheque" : m}</option>)}
                  </select>
                </label>
                <label className="block">
                  <span className="font-medium text-ink">{payment.method === "CHEQUE" ? "Cheque number" : "Transaction reference (UTR)"} *</span>
                  <input
                    value={payment.reference}
                    onChange={(e) => setPayment({ ...payment, reference: e.target.value })}
                    maxLength={100}
                    placeholder={payment.method === "CHEQUE" ? "e.g. 004512" : "e.g. UTR2026122800451"}
                    className={INPUT}
                  />
                </label>
                <label className="block">
                  <span className="font-medium text-ink">Paid on *</span>
                  <input
                    type="date"
                    value={payment.paidOn}
                    max={today()}
                    onChange={(e) => setPayment({ ...payment, paidOn: e.target.value })}
                    className={INPUT}
                  />
                </label>
              </>
            )}
          </div>
        )}
      </Dialog>
    </div>
  );
}
