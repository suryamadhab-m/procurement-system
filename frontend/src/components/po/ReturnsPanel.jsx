import { useCallback, useEffect, useMemo, useState } from "react";
import { PackageX, Undo2 } from "lucide-react";
import api, { errorMessage, unwrap } from "../../api/client";
import { formatDateTime, formatINR } from "../../lib/format";
import StatusBadge from "../ui/StatusBadge";
import { useToast } from "../ui/toastContext";

// Inspection & returns on a PO.
// staff: list, "Reject goods" form (Procurement/Admin after delivery), close settled returns
// supplier: list, accept (replacement / credit note) or dispute
const REASONS = [
  ["DAMAGED", "Damaged"],
  ["WRONG_ITEM", "Wrong item"],
  ["QUALITY_ISSUE", "Quality issue"],
  ["EXPIRED", "Expired"],
  ["OTHER", "Other"],
];
const REASON_LABEL = Object.fromEntries(REASONS);
const RESOLUTION_LABEL = { REPLACEMENT: "Replacement", CREDIT_NOTE: "Credit note" };
const INPUT = "h-10 w-full rounded-lg border border-line px-3 text-sm outline-none focus:border-amber";
const BTN = "cursor-pointer rounded-lg px-3 py-2 text-sm font-semibold disabled:opacity-50";

export default function ReturnsPanel({ poId, mode = "staff", canRaise = false, canClose = false, items = [], onChange }) {
  const toast = useToast();
  const supplier = mode === "supplier";
  const [returns, setReturns] = useState(null);
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState(null);           // staff: the reject-goods form
  const [answer, setAnswer] = useState(null);       // supplier: { id, decision, resolution, note }
  const [closing, setClosing] = useState(null);     // staff: { id, note }

  const base = supplier ? `/supplier/returns/po/${poId}` : `/returns/po/${poId}`;

  const load = useCallback(async () => {
    try {
      setReturns(unwrap(await api.get(base)) ?? []);
    } catch (err) {
      toast(errorMessage(err), "error");
      setReturns([]);
    }
  }, [base, toast]);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  // How much of each line can still be returned: received − returns that hold value
  const returnable = useMemo(() => {
    const held = {};
    (returns ?? []).forEach((r) => {
      if (r.holdsValue) held[r.poItemId] = (held[r.poItemId] ?? 0) + Number(r.quantity);
    });
    return items.map((item) => ({
      ...item,
      returnable: Math.max(0, Number(item.receivedQuantity || 0) - (held[item.id] ?? 0)),
    }));
  }, [items, returns]);

  const run = async (call, message) => {
    setBusy(true);
    try {
      await call();
      toast(message);
      setForm(null);
      setAnswer(null);
      setClosing(null);
      await load();
      onChange?.();
    } catch (err) {
      toast(errorMessage(err), "error");
    } finally {
      setBusy(false);
    }
  };

  const openForm = () => {
    const first = returnable.find((item) => item.returnable > 0);
    if (!first) {
      toast("Nothing left to return: no received quantity that is not already returned.", "error");
      return;
    }
    setForm({ poItemId: first.id, quantity: "1", reason: "DAMAGED", details: "" });
  };

  const selected = form ? returnable.find((item) => item.id === Number(form.poItemId)) : null;

  return (
    <section className="rounded-2xl border border-line bg-white p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="m-0 flex items-center gap-2 text-lg font-bold text-ink">
            <PackageX size={18} aria-hidden="true" /> Inspection &amp; returns
          </h2>
          <p className="mt-1 text-sm text-muted">
            {supplier
              ? "Goods the company rejected at inspection. Accept with a replacement or credit note, or dispute."
              : "Reject damaged, wrong or poor-quality goods after delivery. Their value is held back from the invoice until the supplier answers. A replacement goes back into “still to deliver”."}
          </p>
        </div>
        {!supplier && canRaise && !form && (
          <button type="button" onClick={openForm} className={`${BTN} flex items-center gap-1.5 bg-ink text-white`}>
            <Undo2 size={15} aria-hidden="true" /> Reject goods
          </button>
        )}
      </div>

      {form && (
        <form
          className="mt-4 grid gap-3 rounded-xl border border-line bg-sand/40 p-4 sm:grid-cols-2"
          onSubmit={(event) => {
            event.preventDefault();
            run(() => api.post(`/returns/po/${poId}`, {
              poItemId: Number(form.poItemId),
              quantity: Number(form.quantity),
              reason: form.reason,
              details: form.details,
            }), "Return raised. The supplier has been notified.");
          }}
        >
          <label className="block text-sm">
            <span className="font-medium text-ink">Item</span>
            <select className={`mt-1 ${INPUT}`} value={form.poItemId}
              onChange={(e) => setForm({ ...form, poItemId: e.target.value })}>
              {returnable.map((item) => (
                <option key={item.id} value={item.id} disabled={item.returnable <= 0}>
                  {item.itemName} — up to {item.returnable} {item.unit}
                </option>
              ))}
            </select>
          </label>
          <label className="block text-sm">
            <span className="font-medium text-ink">Quantity rejected</span>
            <input type="number" min="0.01" step="0.01" max={selected?.returnable ?? undefined} required
              className={`mt-1 ${INPUT}`} value={form.quantity}
              onChange={(e) => setForm({ ...form, quantity: e.target.value })} />
          </label>
          <label className="block text-sm">
            <span className="font-medium text-ink">Reason</span>
            <select className={`mt-1 ${INPUT}`} value={form.reason}
              onChange={(e) => setForm({ ...form, reason: e.target.value })}>
              {REASONS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </label>
          <label className="block text-sm">
            <span className="font-medium text-ink">What is wrong (optional)</span>
            <input maxLength={500} className={`mt-1 ${INPUT}`} value={form.details}
              placeholder="e.g. screen cracked on arrival"
              onChange={(e) => setForm({ ...form, details: e.target.value })} />
          </label>
          <div className="flex gap-2 sm:col-span-2">
            <button type="submit" disabled={busy} className={`${BTN} bg-ink text-white`}>Raise return</button>
            <button type="button" onClick={() => setForm(null)} className={`${BTN} border border-line text-ink`}>Cancel</button>
          </div>
        </form>
      )}

      <div className="mt-4">
        {returns === null ? (
          <div className="space-y-2" role="status" aria-label="Loading returns">
            <div className="shimmer h-14 rounded-xl" />
            <div className="shimmer h-14 rounded-xl" />
          </div>
        ) : returns.length === 0 ? (
          <p className="rounded-xl bg-sand/40 p-4 text-sm text-muted">No goods returned on this order.</p>
        ) : (
          <ul className="space-y-3">
            {returns.map((r) => (
              <li key={r.id} className="rounded-xl border border-line p-4">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <p className="m-0 font-semibold text-ink">
                      {r.returnNumber} · {Number(r.quantity)} {r.unit} × {r.itemName}
                    </p>
                    <p className="m-0 mt-0.5 text-xs text-muted">
                      {REASON_LABEL[r.reason] ?? r.reason}{r.details ? ` — ${r.details}` : ""} · {formatINR(r.value)} incl. GST
                      · raised by {r.raisedBy}, {formatDateTime(r.createdAt)}
                    </p>
                  </div>
                  <StatusBadge status={r.status} />
                </div>

                {(r.resolution || r.supplierNote || r.closingNote) && (
                  <div className="mt-2 space-y-0.5 text-sm">
                    {r.resolution && <p className="m-0"><b>Supplier offers:</b> {RESOLUTION_LABEL[r.resolution]}</p>}
                    {r.supplierNote && <p className="m-0"><b>Supplier:</b> {r.supplierNote}</p>}
                    {r.closingNote && <p className="m-0"><b>Closed:</b> {r.closingNote}</p>}
                  </div>
                )}
                {r.holdsValue && r.status !== "CLOSED" && (
                  <p className="m-0 mt-2 text-xs font-semibold text-amber-dark">Value held back from invoicing until settled.</p>
                )}
                {r.status === "ACCEPTED" && r.resolution === "REPLACEMENT" && (
                  <p className="m-0 mt-2 text-xs font-semibold text-amber-dark">
                    Replacement due: {Number(r.quantity)} {r.unit} added back to “still to deliver”. Record it with{" "}
                    {supplier ? "Record delivery" : "Receive goods"}; this return closes itself when {r.itemName} is complete.
                  </p>
                )}
                {r.status === "CLOSED" && r.resolution === "CREDIT_NOTE" && (
                  <p className="m-0 mt-2 text-xs font-semibold text-muted">Credit note: not billable.</p>
                )}

                {/* Supplier answers a new return */}
                {supplier && r.status === "REQUESTED" && (
                  answer?.id === r.id ? (
                    <div className="mt-3 space-y-2 rounded-lg bg-sand/40 p-3">
                      <div className="flex flex-wrap gap-2 text-sm">
                        {[["ACCEPT", "REPLACEMENT", "Accept · send replacement"], ["ACCEPT", "CREDIT_NOTE", "Accept · issue credit note"], ["DISPUTE", null, "Dispute"]].map(([decision, resolution, label]) => (
                          <label key={label} className="flex items-center gap-1.5">
                            <input type="radio" name={`answer-${r.id}`}
                              checked={answer.decision === decision && answer.resolution === resolution}
                              onChange={() => setAnswer({ ...answer, decision, resolution })} />
                            {label}
                          </label>
                        ))}
                      </div>
                      <input maxLength={500} className={INPUT} value={answer.note}
                        placeholder={answer.decision === "DISPUTE" ? "Why do you dispute it? (required)" : "Note (optional)"}
                        onChange={(e) => setAnswer({ ...answer, note: e.target.value })} />
                      <div className="flex gap-2">
                        <button type="button" disabled={busy || (answer.decision === "DISPUTE" && !answer.note.trim())}
                          className={`${BTN} bg-ink text-white`}
                          onClick={() => run(() => api.post(`/supplier/returns/${r.id}/respond`, {
                            decision: answer.decision, resolution: answer.resolution, note: answer.note,
                          }), "Answer sent to the company.")}>
                          Send answer
                        </button>
                        <button type="button" onClick={() => setAnswer(null)} className={`${BTN} border border-line text-ink`}>Cancel</button>
                      </div>
                    </div>
                  ) : (
                    <button type="button" className={`${BTN} mt-3 bg-ink text-white`}
                      onClick={() => setAnswer({ id: r.id, decision: "ACCEPT", resolution: "REPLACEMENT", note: "" })}>
                      Answer this return
                    </button>
                  )
                )}

                {/* Procurement closes a settled return */}
                {!supplier && canClose && (r.status === "ACCEPTED" || r.status === "DISPUTED") && (
                  closing?.id === r.id ? (
                    <div className="mt-3 flex flex-wrap gap-2">
                      <input maxLength={500} className={`${INPUT} flex-1`} value={closing.note}
                        placeholder={r.resolution === "REPLACEMENT" ? "e.g. supplier will not send it; settled another way"
                          : r.resolution === "CREDIT_NOTE" ? "e.g. credit note CN-104 received" : "Decision on the dispute"}
                        onChange={(e) => setClosing({ ...closing, note: e.target.value })} />
                      <button type="button" disabled={busy} className={`${BTN} bg-ink text-white`}
                        onClick={() => run(() => api.post(`/returns/${r.id}/close`, { note: closing.note }), "Return closed.")}>
                        Close return
                      </button>
                      <button type="button" onClick={() => setClosing(null)} className={`${BTN} border border-line text-ink`}>Cancel</button>
                    </div>
                  ) : (
                    <button type="button" className={`${BTN} mt-3 border border-line text-ink`}
                      onClick={() => setClosing({ id: r.id, note: "" })}>
                      {r.resolution === "REPLACEMENT" ? "Close return" : r.resolution === "CREDIT_NOTE" ? "Credit note received — close" : "Settle dispute — close"}
                    </button>
                  )
                )}
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}
