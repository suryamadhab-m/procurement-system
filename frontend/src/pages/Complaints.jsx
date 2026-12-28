import { useCallback, useEffect, useMemo, useState } from "react";
import { MessageSquarePlus } from "lucide-react";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import Dialog from "../components/ui/Dialog";
import StatusBadge from "../components/ui/StatusBadge";
import FilterChips from "../components/ui/FilterChips";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import { formatDate, formatDateTime } from "../lib/format";

// Category → who handles it (same rule as the backend)
const CATEGORIES = [
  { value: "DELIVERY", label: "Delivery problem", team: "Procurement", role: "PROCUREMENT_OFFICER" },
  { value: "QUALITY", label: "Quality of goods", team: "Procurement", role: "PROCUREMENT_OFFICER" },
  { value: "SUPPLIER_CONDUCT", label: "Supplier conduct", team: "Procurement", role: "PROCUREMENT_OFFICER", staffOnly: true },
  { value: "PAYMENT", label: "Payment", team: "Finance", role: "FINANCE" },
  { value: "PORTAL_ISSUE", label: "Portal / app issue", team: "Admin", role: "ADMIN" },
  { value: "OTHER", label: "Other", team: "Admin", role: "ADMIN" },
];
const TEAM = { PROCUREMENT_OFFICER: "Procurement", FINANCE: "Finance", ADMIN: "Admin" };
const categoryLabel = (value) => CATEGORIES.find((c) => c.value === value)?.label ?? value;

const FILTERS = [
  { value: "ACTIVE", label: "Open & in progress" },
  { value: "RESOLVED", label: "Resolved" },
  { value: "CLOSED", label: "Closed" },
  { value: "ALL", label: "All" },
];

const EMPTY_FORM = { category: "DELIVERY", poNumber: "", subject: "", description: "" };
const INPUT = "mt-1 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber";

// Complaint box for staff (/complaints) and suppliers (/supplier/complaints)
export default function Complaints() {
  const toast = useToast();
  const me = useCurrentUser();
  const isSupplier = Boolean(me?.roles?.includes("SUPPLIER"));

  const [complaints, setComplaints] = useState([]);
  const [orders, setOrders] = useState([]); // supplier: own POs for the dropdown
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState("ACTIVE");
  const [showNew, setShowNew] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [selected, setSelected] = useState(null);
  const [resolution, setResolution] = useState("");
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      setComplaints(unwrap(await api.get("/complaints")) || []);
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

  useEffect(() => {
    if (!isSupplier) return;
    api.get("/supplier/orders").then((response) => setOrders(unwrap(response) || [])).catch(() => {});
  }, [isSupplier]);

  const categories = CATEGORIES.filter((c) => !(isSupplier && c.staffOnly));
  const team = CATEGORIES.find((c) => c.value === form.category)?.team;

  const shown = useMemo(() => complaints.filter((c) => {
    if (filter === "ALL") return true;
    if (filter === "ACTIVE") return c.status === "OPEN" || c.status === "IN_PROGRESS";
    return c.status === filter;
  }), [complaints, filter]);

  const isHandler = (c) => !isSupplier && (me?.roles?.includes("ADMIN") || me?.roles?.includes(c.handlerRole));
  const isRaiser = (c) => c.raisedById === me?.id;

  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    try {
      const created = unwrap(await api.post("/complaints", { ...form, poNumber: form.poNumber || null }));
      toast(`Complaint ${created.complaintNumber} sent to the ${TEAM[created.handlerRole]} team.`);
      setShowNew(false);
      setForm(EMPTY_FORM);
      await load();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const act = async (action, body) => {
    setSaving(true);
    try {
      const updated = unwrap(await api.post(`/complaints/${selected.id}/${action}`, body));
      setSelected(updated);
      setResolution("");
      toast({ start: "Marked in progress.", resolve: "Complaint resolved.", close: "Complaint closed.", reopen: "Complaint reopened." }[action]);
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
        title="Complaints"
        subtitle={isSupplier
          ? "Raise a complaint with the company and follow it until it is solved."
          : "Raise a complaint, or handle the ones for your team."}
        actions={<Button icon={MessageSquarePlus} onClick={() => setShowNew(true)}>Raise complaint</Button>}
      />

      <FilterChips
        options={FILTERS.map((f) => ({
          ...f,
          count: f.value === "ALL" ? complaints.length
            : complaints.filter((c) => (f.value === "ACTIVE" ? c.status === "OPEN" || c.status === "IN_PROGRESS" : c.status === f.value)).length,
        }))}
        value={filter}
        onChange={setFilter}
      />

      {loading ? (
        <div className="rounded-xl border border-line bg-white p-6 text-sm text-muted">Loading complaints…</div>
      ) : shown.length === 0 ? (
        <div className="rounded-xl border border-line bg-white p-6 text-sm text-muted">No complaints here.</div>
      ) : (
        <div className="overflow-x-auto rounded-xl border border-line bg-white">
          <table className="w-full min-w-[760px] border-collapse text-sm">
            <thead className="bg-[#FBF7EF] text-left text-xs text-muted">
              <tr>
                <th className="px-4 py-3 font-semibold">Complaint</th>
                <th className="px-4 py-3 font-semibold">Raised by</th>
                <th className="px-4 py-3 font-semibold">PO</th>
                <th className="px-4 py-3 font-semibold">Handled by</th>
                <th className="px-4 py-3 font-semibold">Status</th>
                <th className="px-4 py-3 font-semibold">Raised on</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((c) => (
                <tr
                  key={c.id}
                  tabIndex={0}
                  onClick={() => setSelected(c)}
                  onKeyDown={(e) => (e.key === "Enter" || e.key === " ") && setSelected(c)}
                  className="cursor-pointer border-t border-line-soft hover:bg-[#FBF7EF]"
                >
                  <td className="px-4 py-3">
                    <span className="block font-semibold text-ink">{c.subject}</span>
                    <span className="text-xs text-muted">{c.complaintNumber} · {categoryLabel(c.category)}</span>
                  </td>
                  <td className="px-4 py-3 text-text">
                    {isRaiser(c) ? "You" : c.raisedByName}
                    {c.fromSupplier && <span className="block text-xs text-muted">Supplier</span>}
                  </td>
                  <td className="px-4 py-3 text-text">{c.poNumber ?? "—"}</td>
                  <td className="px-4 py-3 text-text">{TEAM[c.handlerRole]}</td>
                  <td className="px-4 py-3"><StatusBadge status={c.status} /></td>
                  <td className="px-4 py-3 text-text">{formatDate(c.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Dialog
        open={showNew}
        title="Raise a complaint"
        onClose={() => setShowNew(false)}
        width={560}
      >
        <form onSubmit={submit} className="space-y-4 text-sm">
          <label className="block">
            <span className="font-medium text-ink">What is it about? *</span>
            <select value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })} className={INPUT}>
              {categories.map((c) => <option key={c.value} value={c.value}>{c.label}</option>)}
            </select>
            <span className="mt-1 block text-xs text-muted">Goes to the {team} team.</span>
          </label>

          <label className="block">
            <span className="font-medium text-ink">Purchase order (optional)</span>
            {isSupplier ? (
              <select value={form.poNumber} onChange={(e) => setForm({ ...form, poNumber: e.target.value })} className={INPUT}>
                <option value="">Not about a specific order</option>
                {orders.map((o) => <option key={o.id} value={o.poNumber}>{o.poNumber}</option>)}
              </select>
            ) : (
              <input
                value={form.poNumber}
                onChange={(e) => setForm({ ...form, poNumber: e.target.value })}
                placeholder="e.g. PO-2026-00001"
                maxLength={30}
                className={INPUT}
              />
            )}
          </label>

          <label className="block">
            <span className="font-medium text-ink">Subject *</span>
            <input
              required
              value={form.subject}
              onChange={(e) => setForm({ ...form, subject: e.target.value })}
              maxLength={150}
              placeholder="e.g. One laptop arrived damaged"
              className={INPUT}
            />
          </label>

          <label className="block">
            <span className="font-medium text-ink">Details *</span>
            <textarea
              required
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
              maxLength={1000}
              rows={4}
              className="mt-1 w-full rounded-lg border border-line p-3 outline-none focus:border-amber"
            />
          </label>

          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setShowNew(false)}>Cancel</Button>
            <Button type="submit" loading={saving}>Send complaint</Button>
          </div>
        </form>
      </Dialog>

      <Dialog
        open={Boolean(selected)}
        title={selected ? `${selected.complaintNumber} · ${selected.subject}` : ""}
        onClose={() => setSelected(null)}
        width={600}
      >
        {selected && (
          <div className="space-y-4 text-sm text-text">
            <div className="flex flex-wrap items-center gap-2">
              <StatusBadge status={selected.status} />
              <span className="text-muted">
                {categoryLabel(selected.category)} · handled by {TEAM[selected.handlerRole]}
                {selected.poNumber && ` · ${selected.poNumber}`}
                {selected.supplierName && ` · ${selected.supplierName}`}
              </span>
            </div>
            <div>
              <div className="text-xs text-muted">Raised by {isRaiser(selected) ? "you" : selected.raisedByName} on {formatDateTime(selected.createdAt)}</div>
              <p className="mt-1 whitespace-pre-wrap">{selected.description}</p>
            </div>

            {selected.resolution && (
              <div className="rounded-lg border border-[#CFE6D7] bg-[#F1F8F3] p-3">
                <div className="text-xs font-semibold text-[#14532D]">
                  Resolution by {selected.resolvedByName} · {formatDateTime(selected.resolvedAt)}
                </div>
                <p className="m-0 mt-1 whitespace-pre-wrap">{selected.resolution}</p>
              </div>
            )}

            {isHandler(selected) && (selected.status === "OPEN" || selected.status === "IN_PROGRESS") && (
              <div className="space-y-2 border-t border-line pt-4">
                <label className="block">
                  <span className="font-medium text-ink">Resolution</span>
                  <textarea
                    value={resolution}
                    onChange={(e) => setResolution(e.target.value)}
                    maxLength={1000}
                    rows={3}
                    placeholder="What was done to solve it"
                    className="mt-1 w-full rounded-lg border border-line p-3 outline-none focus:border-amber"
                  />
                </label>
                <div className="flex flex-wrap justify-end gap-2">
                  {selected.status === "OPEN" && (
                    <Button variant="secondary" loading={saving} onClick={() => act("start")}>Start working on it</Button>
                  )}
                  <Button
                    loading={saving}
                    onClick={() => (resolution.trim() ? act("resolve", { resolution: resolution.trim() }) : toast("Write the resolution first.", "error"))}
                  >
                    Mark resolved
                  </Button>
                </div>
              </div>
            )}

            {isRaiser(selected) && selected.status === "RESOLVED" && (
              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-4">
                <span className="text-muted">Is the problem solved?</span>
                <div className="flex gap-2">
                  <Button variant="secondary" loading={saving} onClick={() => act("reopen")}>No, reopen</Button>
                  <Button variant="success" loading={saving} onClick={() => act("close")}>Yes, close it</Button>
                </div>
              </div>
            )}
          </div>
        )}
      </Dialog>
    </div>
  );
}
