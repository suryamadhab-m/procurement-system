import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import StatusBadge from "../components/ui/StatusBadge";
import { LoadingCard } from "../components/ui/Skeleton";
import { useToast } from "../components/ui/toastContext";
import { formatDate, formatDateTime, formatINR } from "../lib/format";

// Supplier portal → Quotations: requests for prices from the company.
// Enter a unit price (before GST) for every item and the delivery time, or decline.
// Quotes are sealed: you never see other suppliers' prices. You can revise until the last date.
const INPUT = "h-10 w-full rounded-lg border border-line px-3 text-sm outline-none focus:border-amber";
const GST = 0.18;

export default function SupplierQuotations() {
  const toast = useToast();
  const [quotes, setQuotes] = useState(null);
  const [drafts, setDrafts] = useState({});          // quoteId → { prices: {itemId: value}, deliveryDays, note }
  const [busy, setBusy] = useState(null);

  const load = useCallback(async () => {
    try {
      const list = unwrap(await api.get("/supplier/quotes")) ?? [];
      setQuotes(list);
      const next = {};
      list.forEach((q) => {
        next[q.quoteId] = {
          prices: Object.fromEntries(q.items.map((i) => [i.id, i.myPrice != null ? String(i.myPrice) : ""])),
          deliveryDays: q.deliveryDays != null ? String(q.deliveryDays) : "",
          note: q.quoteNote ?? "",
        };
      });
      setDrafts(next);
    } catch (err) {
      toast(errorMessage(err), "error");
      setQuotes([]);
    }
  }, [toast]);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  const update = (quoteId, patch) => setDrafts((d) => ({ ...d, [quoteId]: { ...d[quoteId], ...patch } }));

  const totalOf = (q) => {
    const d = drafts[q.quoteId];
    if (!d) return 0;
    const net = q.items.reduce((sum, i) => sum + Number(d.prices[i.id] || 0) * Number(i.quantity), 0);
    return net * (1 + GST);
  };

  const submit = async (q) => {
    const d = drafts[q.quoteId];
    setBusy(q.quoteId);
    try {
      await api.post(`/supplier/quotes/${q.quoteId}`, {
        deliveryDays: Number(d.deliveryDays),
        note: d.note,
        lines: q.items.map((i) => ({ requisitionItemId: i.id, unitPrice: Number(d.prices[i.id]) })),
      });
      toast(q.status === "SUBMITTED" ? "Quotation updated." : "Quotation sent to the company.");
      await load();
    } catch (err) {
      toast(errorMessage(err), "error");
    } finally {
      setBusy(null);
    }
  };

  const decline = async (q) => {
    setBusy(q.quoteId);
    try {
      await api.post(`/supplier/quotes/${q.quoteId}/decline`, { note: drafts[q.quoteId]?.note });
      toast("You declined this request.");
      await load();
    } catch (err) {
      toast(errorMessage(err), "error");
    } finally {
      setBusy(null);
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader title="Quotations" subtitle="Price requests from the company. Your prices are only seen by the company." />

      {quotes === null ? (
        <LoadingCard label="Loading quotation requests" />
      ) : quotes.length === 0 ? (
        <div className="rounded-xl border border-line bg-white p-8 text-center text-sm text-muted">No quotation requests yet.</div>
      ) : (
        quotes.map((q) => {
          const d = drafts[q.quoteId] ?? { prices: {}, deliveryDays: "", note: "" };
          const complete = q.items.every((i) => Number(d.prices[i.id]) > 0) && Number(d.deliveryDays) >= 1;
          return (
            <section key={q.quoteId} className="fade-up rounded-2xl border border-line bg-white p-5">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <p className="m-0 font-display text-lg font-bold text-ink">{q.rfqNumber} · {q.title}</p>
                  <p className="m-0 mt-0.5 text-sm text-muted">
                    Quote by {formatDate(q.dueDate)}{q.submittedAt ? ` · sent ${formatDateTime(q.submittedAt)}` : ""}
                  </p>
                  {q.note && <p className="m-0 mt-1 text-sm"><b>From the company:</b> {q.note}</p>}
                </div>
                <StatusBadge status={q.status} />
              </div>

              {q.status === "AWARDED" && (
                <p className="mt-3 rounded-lg bg-emerald-50 p-3 text-sm font-semibold text-emerald-800">
                  Your quotation was selected.{" "}
                  {q.poId && <Link to={`/supplier/orders/${q.poId}`} className="underline">Open the purchase order</Link>}
                </p>
              )}

              <div className="mt-4 overflow-x-auto">
                <table className="w-full min-w-[520px] text-left text-sm">
                  <thead>
                    <tr className="border-b border-line text-muted">
                      <th className="px-3 py-2">Item</th>
                      <th className="px-3 py-2 text-right">Qty</th>
                      <th className="px-3 py-2 text-right">Your unit price (₹, before GST)</th>
                    </tr>
                  </thead>
                  <tbody>
                    {q.items.map((i) => (
                      <tr key={i.id} className="border-b border-line-soft">
                        <td className="px-3 py-2">
                          <span className="font-medium text-ink">{i.itemName}</span>
                          {i.specification && <span className="block text-xs text-muted">{i.specification}</span>}
                        </td>
                        <td className="px-3 py-2 text-right">{Number(i.quantity)} {i.unit}</td>
                        <td className="px-3 py-2 text-right">
                          {q.canQuote ? (
                            <input type="number" min="0.01" step="0.01" aria-label={`Price for ${i.itemName}`}
                              className={`${INPUT} ml-auto max-w-40 text-right`} value={d.prices[i.id] ?? ""}
                              onChange={(e) => update(q.quoteId, { prices: { ...d.prices, [i.id]: e.target.value } })} />
                          ) : (
                            i.myPrice != null ? formatINR(i.myPrice) : "—"
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {q.canQuote ? (
                <div className="mt-4 grid gap-3 sm:grid-cols-[160px_1fr_auto] sm:items-end">
                  <label className="block text-sm">
                    <span className="font-medium text-ink">Delivery in (days)</span>
                    <input type="number" min="1" max="365" className={`mt-1 ${INPUT}`} value={d.deliveryDays}
                      onChange={(e) => update(q.quoteId, { deliveryDays: e.target.value })} />
                  </label>
                  <label className="block text-sm">
                    <span className="font-medium text-ink">Note (optional)</span>
                    <input maxLength={500} className={`mt-1 ${INPUT}`} value={d.note} placeholder="e.g. 1-year warranty included"
                      onChange={(e) => update(q.quoteId, { note: e.target.value })} />
                  </label>
                  <div className="text-right text-sm">
                    <span className="block text-muted">Total incl. 18% GST</span>
                    <span className="font-display text-xl font-bold text-ink">{formatINR(totalOf(q))}</span>
                  </div>
                  <div className="flex flex-wrap gap-2 sm:col-span-3">
                    <button type="button" disabled={!complete || busy === q.quoteId} onClick={() => submit(q)}
                      className="cursor-pointer rounded-lg bg-ink px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">
                      {q.status === "SUBMITTED" ? "Update quotation" : "Send quotation"}
                    </button>
                    {q.status === "INVITED" && (
                      <button type="button" disabled={busy === q.quoteId} onClick={() => decline(q)}
                        className="cursor-pointer rounded-lg border border-line px-4 py-2 text-sm font-semibold text-ink">
                        Decline
                      </button>
                    )}
                  </div>
                </div>
              ) : (
                <p className="mt-3 text-sm text-muted">
                  {q.totalAmount != null && <>Your total: <b className="text-ink">{formatINR(q.totalAmount)}</b> incl. GST
                    {q.deliveryDays ? `, delivery in ${q.deliveryDays} days` : ""}. </>}
                  {q.status === "LOST" && "Another quotation was selected this time."}
                  {q.status === "DECLINED" && "You declined this request."}
                  {q.status === "INVITED" && q.rfqStatus === "OPEN" && "The last date has passed."}
                  {q.rfqStatus === "CANCELLED" && "The company cancelled this request."}
                </p>
              )}
            </section>
          );
        })
      )}
    </div>
  );
}
