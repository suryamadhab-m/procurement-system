import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { Award, Clock, Plus, TrendingDown, X } from "lucide-react";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import Dialog from "../components/ui/Dialog";
import StatusBadge from "../components/ui/StatusBadge";
import { LoadingCard } from "../components/ui/Skeleton";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import { formatDate, formatDateTime, formatINR } from "../lib/format";

// Procurement → Quotations (RFQ). Ask 2–5 suppliers for prices on an approved requisition, compare the
// sealed quotes side by side, award the best one: the PO is created with those prices and sent.
const INPUT = "h-10 w-full rounded-lg border border-line px-3 text-sm outline-none focus:border-amber";

function inDays(days) {
  const d = new Date();
  d.setDate(d.getDate() + days);
  return d.toISOString().slice(0, 10);
}

export default function Quotations() {
  const toast = useToast();
  const me = useCurrentUser();
  const canManage = Boolean(me?.roles?.some((r) => r === "PROCUREMENT_OFFICER" || r === "ADMIN"));
  const [params, setParams] = useSearchParams();

  const [rfqs, setRfqs] = useState(null);
  const [openId, setOpenId] = useState(null);
  const [busy, setBusy] = useState(false);
  const [confirm, setConfirm] = useState(null);         // { rfq, quote } before awarding

  // New RFQ dialog
  const [dialog, setDialog] = useState(false);
  const [requisitions, setRequisitions] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [form, setForm] = useState({ requisitionId: "", supplierIds: [], dueDate: inDays(3), note: "" });

  const load = useCallback(async () => {
    try {
      const list = unwrap(await api.get("/rfqs")) ?? [];
      setRfqs(list);
      setOpenId((current) => current ?? list[0]?.id ?? null);
    } catch (err) {
      toast(errorMessage(err), "error");
      setRfqs([]);
    }
  }, [toast]);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  const openDialog = useCallback(async (requisitionId = "") => {
    try {
      const [prs, sups] = await Promise.all([
        api.get("/requisitions", { params: { status: "APPROVED" } }),
        api.get("/suppliers", { params: { status: "ACTIVE" } }),
      ]);
      setRequisitions(unwrap(prs) ?? []);
      setSuppliers(unwrap(sups) ?? []);
      setForm({ requisitionId: requisitionId ? String(requisitionId) : "", supplierIds: [], dueDate: inDays(3), note: "" });
      setDialog(true);
    } catch (err) {
      toast(errorMessage(err), "error");
    }
  }, [toast]);

  // Opened from a requisition page: /quotations?pr=12
  useEffect(() => {
    const pr = params.get("pr");
    if (!pr || !canManage) return undefined;
    const timer = setTimeout(() => {
      openDialog(pr);
      setParams({}, { replace: true });
    }, 0);
    return () => clearTimeout(timer);
  }, [params, setParams, canManage, openDialog]);

  const toggleSupplier = (id) =>
    setForm((f) => ({
      ...f,
      supplierIds: f.supplierIds.includes(id) ? f.supplierIds.filter((s) => s !== id) : [...f.supplierIds, id],
    }));

  const create = async () => {
    setBusy(true);
    try {
      const saved = unwrap(await api.post("/rfqs", {
        requisitionId: Number(form.requisitionId),
        supplierIds: form.supplierIds,
        dueDate: form.dueDate,
        note: form.note,
      }));
      toast(`${saved.rfqNumber} sent to ${saved.invited} suppliers.`);
      setDialog(false);
      setOpenId(saved.id);
      await load();
    } catch (err) {
      toast(errorMessage(err), "error");
    } finally {
      setBusy(false);
    }
  };

  const award = async () => {
    const { rfq, quote } = confirm;
    setBusy(true);
    try {
      const saved = unwrap(await api.post(`/rfqs/${rfq.id}/award/${quote.id}`));
      toast(`Awarded to ${quote.supplierName}. ${saved.poNumber} sent to the supplier.`);
      setConfirm(null);
      await load();
    } catch (err) {
      toast(errorMessage(err), "error");
    } finally {
      setBusy(false);
    }
  };

  const cancelRfq = async (rfq) => {
    setBusy(true);
    try {
      await api.post(`/rfqs/${rfq.id}/cancel`);
      toast(`${rfq.rfqNumber} cancelled.`);
      await load();
    } catch (err) {
      toast(errorMessage(err), "error");
    } finally {
      setBusy(false);
    }
  };

  const selectedPr = useMemo(
    () => requisitions.find((r) => String(r.id) === String(form.requisitionId)),
    [requisitions, form.requisitionId],
  );

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quotations (RFQ)"
        subtitle="Ask several suppliers for prices, compare sealed quotes, award the best one"
        actions={canManage && <Button icon={Plus} onClick={() => openDialog()}>Request quotations</Button>}
      />

      {rfqs === null ? (
        <LoadingCard label="Loading quotations" />
      ) : rfqs.length === 0 ? (
        <div className="rounded-xl border border-line bg-white p-8 text-center text-sm text-muted">
          No quotation requests yet. Use <b>Request quotations</b> for an approved requisition that has no PO
          — for example when no catalog supplier had the items in stock.
        </div>
      ) : (
        <div className="stagger space-y-4">
          {rfqs.map((rfq) => {
            const open = openId === rfq.id;
            return (
              <section key={rfq.id} className="rounded-2xl border border-line bg-white">
                <button
                  type="button"
                  onClick={() => setOpenId(open ? null : rfq.id)}
                  className="flex w-full cursor-pointer flex-wrap items-center justify-between gap-3 p-5 text-left"
                  aria-expanded={open}
                >
                  <div>
                    <p className="m-0 font-display text-lg font-bold text-ink">{rfq.rfqNumber} · {rfq.title}</p>
                    <p className="m-0 mt-0.5 text-sm text-muted">
                      {rfq.prNumber}{rfq.department ? ` · ${rfq.department}` : ""} · quotes due {formatDate(rfq.dueDate)}
                      {" "}· {rfq.submitted} of {rfq.invited} quoted
                    </p>
                  </div>
                  <span className="flex items-center gap-2">
                    {rfq.poNumber && <span className="text-sm font-semibold text-ink">{rfq.poNumber}</span>}
                    <StatusBadge status={rfq.status} />
                  </span>
                </button>

                {open && (
                  <div className="border-t border-line-soft p-5">
                    {rfq.note && <p className="mt-0 text-sm"><b>Note to suppliers:</b> {rfq.note}</p>}
                    <div className="overflow-x-auto">
                      <table className="w-full min-w-[640px] text-left text-sm">
                        <thead>
                          <tr className="border-b border-line text-muted">
                            <th className="px-3 py-2">Item</th>
                            <th className="px-3 py-2 text-right">Qty</th>
                            {rfq.quotes.map((q) => (
                              <th key={q.id} className="px-3 py-2 text-right">
                                <span className="block font-semibold text-ink">{q.supplierName}</span>
                                <span className="text-xs">{q.supplierCode}{q.rating != null ? ` · ★ ${Number(q.rating).toFixed(1)}` : ""}</span>
                                <span className="mt-1 block"><StatusBadge status={q.status} /></span>
                              </th>
                            ))}
                          </tr>
                        </thead>
                        <tbody>
                          {rfq.items.map((item) => (
                            <tr key={item.id} className="border-b border-line-soft">
                              <td className="px-3 py-2">
                                <span className="font-medium text-ink">{item.itemName}</span>
                                {item.estimatedUnitPrice != null && (
                                  <span className="block text-xs text-muted">Estimate {formatINR(item.estimatedUnitPrice)}</span>
                                )}
                              </td>
                              <td className="px-3 py-2 text-right">{Number(item.quantity)} {item.unit}</td>
                              {rfq.quotes.map((q) => (
                                <td key={q.id} className="px-3 py-2 text-right">
                                  {q.prices[item.id] != null ? formatINR(q.prices[item.id]) : <span className="text-muted">—</span>}
                                </td>
                              ))}
                            </tr>
                          ))}
                          <tr className="border-b border-line-soft">
                            <td className="px-3 py-2 font-semibold text-ink" colSpan={2}>Delivery time</td>
                            {rfq.quotes.map((q) => (
                              <td key={q.id} className="px-3 py-2 text-right">
                                {q.deliveryDays ? `${q.deliveryDays} days` : "—"}
                                {q.fastest && (
                                  <span className="ml-1 inline-flex items-center gap-0.5 rounded-full bg-blue-100 px-2 py-0.5 text-[11px] font-semibold text-blue-800">
                                    <Clock size={11} aria-hidden="true" /> Fastest
                                  </span>
                                )}
                              </td>
                            ))}
                          </tr>
                          <tr>
                            <td className="px-3 py-3 font-bold text-ink" colSpan={2}>Total incl. 18% GST</td>
                            {rfq.quotes.map((q) => (
                              <td key={q.id} className={`px-3 py-3 text-right font-bold ${q.lowest ? "text-success" : "text-ink"}`}>
                                {q.totalAmount != null ? formatINR(q.totalAmount) : "—"}
                                {q.lowest && (
                                  <span className="ml-1 inline-flex items-center gap-0.5 rounded-full bg-emerald-100 px-2 py-0.5 text-[11px] font-semibold text-emerald-800">
                                    <TrendingDown size={11} aria-hidden="true" /> Lowest
                                  </span>
                                )}
                                {q.note && <span className="mt-1 block text-xs font-normal text-muted">“{q.note}”</span>}
                                {q.submittedAt && <span className="block text-[11px] font-normal text-muted">{formatDateTime(q.submittedAt)}</span>}
                                {canManage && rfq.status === "OPEN" && q.status === "SUBMITTED" && (
                                  <button
                                    type="button"
                                    onClick={() => setConfirm({ rfq, quote: q })}
                                    className="mt-2 inline-flex cursor-pointer items-center gap-1 rounded-lg bg-ink px-3 py-1.5 text-xs font-semibold text-white"
                                  >
                                    <Award size={13} aria-hidden="true" /> Award
                                  </button>
                                )}
                              </td>
                            ))}
                          </tr>
                        </tbody>
                      </table>
                    </div>

                    <div className="mt-4 flex flex-wrap items-center justify-between gap-3 text-sm text-muted">
                      <span>Requested by {rfq.createdBy}, {formatDateTime(rfq.createdAt)}. Suppliers never see each other&apos;s prices.</span>
                      <span className="flex gap-2">
                        {rfq.poId && (
                          <Link to={`/purchase-orders/${rfq.poId}`} className="font-semibold text-ink underline">Open {rfq.poNumber}</Link>
                        )}
                        <Link to={`/requisitions/${rfq.requisitionId}`} className="font-semibold text-ink underline">Open {rfq.prNumber}</Link>
                        {canManage && rfq.status === "OPEN" && (
                          <button type="button" disabled={busy} onClick={() => cancelRfq(rfq)}
                            className="inline-flex cursor-pointer items-center gap-1 font-semibold text-danger">
                            <X size={14} aria-hidden="true" /> Cancel RFQ
                          </button>
                        )}
                      </span>
                    </div>
                  </div>
                )}
              </section>
            );
          })}
        </div>
      )}

      <Dialog
        open={dialog}
        width={620}
        title="Request quotations"
        onClose={() => setDialog(false)}
        footer={
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setDialog(false)}>Cancel</Button>
            <Button loading={busy} onClick={create}
              disabled={!form.requisitionId || form.supplierIds.length < 2 || !form.dueDate}>
              Send to {form.supplierIds.length || ""} supplier{form.supplierIds.length === 1 ? "" : "s"}
            </Button>
          </div>
        }
      >
        <div className="space-y-4">
          <label className="block text-sm">
            <span className="font-medium text-ink">Approved requisition (no PO yet)</span>
            <select className={`mt-1 ${INPUT}`} value={form.requisitionId}
              onChange={(e) => setForm({ ...form, requisitionId: e.target.value })}>
              <option value="">Choose…</option>
              {requisitions.map((r) => (
                <option key={r.id} value={r.id}>{r.prNumber} · {r.title} · {formatINR(r.totalAmount)}</option>
              ))}
            </select>
            {requisitions.length === 0 && (
              <span className="mt-1 block text-xs text-muted">No approved requisition is waiting for a PO.</span>
            )}
          </label>
          {selectedPr && (
            <ul className="m-0 list-disc rounded-lg bg-sand/50 py-2 pl-8 pr-3 text-sm">
              {(selectedPr.items ?? []).map((i) => <li key={i.id}>{Number(i.quantity)} {i.unit} × {i.itemName}</li>)}
            </ul>
          )}

          <fieldset className="text-sm">
            <legend className="font-medium text-ink">Suppliers to invite (2 to 5)</legend>
            <div className="mt-1 grid gap-2 sm:grid-cols-2">
              {suppliers.map((s) => (
                <label key={s.id} className={`flex cursor-pointer items-center gap-2 rounded-lg border p-2 ${form.supplierIds.includes(s.id) ? "border-ink bg-sand/50" : "border-line"}`}>
                  <input type="checkbox" checked={form.supplierIds.includes(s.id)} onChange={() => toggleSupplier(s.id)}
                    disabled={!form.supplierIds.includes(s.id) && form.supplierIds.length >= 5} />
                  <span>
                    <span className="block font-medium text-ink">{s.legalName}</span>
                    <span className="text-xs text-muted">{s.supplierCode}{s.rating != null ? ` · ★ ${Number(s.rating).toFixed(1)}` : ""}</span>
                  </span>
                </label>
              ))}
            </div>
          </fieldset>

          <div className="grid gap-3 sm:grid-cols-2">
            <label className="block text-sm">
              <span className="font-medium text-ink">Last date for quotes</span>
              <input type="date" min={inDays(0)} className={`mt-1 ${INPUT}`} value={form.dueDate}
                onChange={(e) => setForm({ ...form, dueDate: e.target.value })} />
            </label>
            <label className="block text-sm">
              <span className="font-medium text-ink">Note to suppliers (optional)</span>
              <input maxLength={500} className={`mt-1 ${INPUT}`} value={form.note} placeholder="e.g. delivery to Bhubaneswar office"
                onChange={(e) => setForm({ ...form, note: e.target.value })} />
            </label>
          </div>
        </div>
      </Dialog>

      <Dialog
        open={Boolean(confirm)}
        title="Award this quotation?"
        onClose={() => setConfirm(null)}
        footer={
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setConfirm(null)}>Back</Button>
            <Button loading={busy} onClick={award}>Award and send PO</Button>
          </div>
        }
      >
        {confirm && (
          <p className="m-0 text-sm">
            A purchase order for <b>{confirm.rfq.title}</b> will be created with <b>{confirm.quote.supplierName}</b>&apos;s
            prices ({formatINR(confirm.quote.totalAmount)} incl. GST, delivery in {confirm.quote.deliveryDays} days) and sent
            to them. The other suppliers will be told they were not selected.
            {!confirm.quote.lowest && <span className="mt-2 block font-semibold text-amber-dark">This is not the lowest quote.</span>}
          </p>
        )}
      </Dialog>
    </div>
  );
}
