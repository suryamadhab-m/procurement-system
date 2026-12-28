import { useCallback, useEffect, useState } from "react";
import { DoorOpen } from "lucide-react";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import Dialog from "../components/ui/Dialog";
import StatusBadge from "../components/ui/StatusBadge";
import { useToast } from "../components/ui/toastContext";
import { formatDate } from "../lib/format";

const INPUT = "mt-1 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber";
const today = () => new Date().toISOString().slice(0, 10);

// Supplier portal: partnership status, and a request to end the partnership (Admin decides).
export default function SupplierPartnership() {
  const toast = useToast();
  const [data, setData] = useState(null);
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState({ reason: "", lastWorkingDate: "" });
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      setData(unwrap(await api.get("/supplier/partnership")));
    } catch (error) {
      toast(errorMessage(error), "error");
    }
  }, [toast]);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  const pending = data?.requests?.find((r) => r.status === "PENDING");

  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    try {
      await api.post("/supplier/partnership/exit", { reason: form.reason.trim(), lastWorkingDate: form.lastWorkingDate });
      toast("Your request was sent to the Admin.");
      setShowForm(false);
      setForm({ reason: "", lastWorkingDate: "" });
      await load();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const withdraw = async () => {
    setSaving(true);
    try {
      await api.post(`/supplier/partnership/exit/${pending.id}/withdraw`);
      toast("Request withdrawn. Your partnership continues.");
      await load();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  if (!data) {
    return <div className="rounded-xl border border-line bg-white p-6 text-sm text-muted">Loading…</div>;
  }

  return (
    <div className="space-y-6">
      <PageHeader title="Partnership" subtitle="Your status with the company. You can ask to end the partnership; the Admin reviews the request." />

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-line bg-white p-4">
          <div className="text-xs text-muted">Company</div>
          <div className="mt-1 font-semibold text-ink">{data.supplierName}</div>
          <div className="text-xs text-muted">{data.supplierCode}</div>
        </div>
        <div className="rounded-xl border border-line bg-white p-4">
          <div className="text-xs text-muted">Status</div>
          <div className="mt-2"><StatusBadge status={data.supplierStatus} /></div>
        </div>
        <div className="rounded-xl border border-line bg-white p-4">
          <div className="text-xs text-muted">Open orders</div>
          <div className="mt-1 font-display text-2xl font-bold text-ink">{data.openOrders}</div>
          <div className="text-xs text-muted">must be delivered before you leave</div>
        </div>
      </div>

      {pending ? (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#F2D7A6] bg-[#FDF6E9] p-4 text-sm">
          <span className="text-text">
            Your request to end the partnership from <b className="text-ink">{formatDate(pending.lastWorkingDate)}</b> is waiting for the Admin.
          </span>
          <Button variant="secondary" loading={saving} onClick={withdraw}>Withdraw request</Button>
        </div>
      ) : data.canRequestExit ? (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line bg-white p-4 text-sm">
          <span className="text-text">Want to stop working with us? Send a request with your reason and last working day.</span>
          <Button variant="danger" icon={DoorOpen} onClick={() => setShowForm(true)}>End partnership</Button>
        </div>
      ) : (
        <div className="rounded-xl border border-line bg-white p-4 text-sm text-muted">
          {data.supplierStatus === "INACTIVE" ? "Your partnership has ended. You can still see your past orders and invoices." : "An exit request is not possible with your current status."}
        </div>
      )}

      {data.requests.length > 0 && (
        <div className="overflow-x-auto rounded-xl border border-line bg-white">
          <table className="w-full min-w-[640px] border-collapse text-sm">
            <thead className="bg-[#FBF7EF] text-left text-xs text-muted">
              <tr>
                <th className="px-4 py-3 font-semibold">Requested</th>
                <th className="px-4 py-3 font-semibold">Last working day</th>
                <th className="px-4 py-3 font-semibold">Reason</th>
                <th className="px-4 py-3 font-semibold">Status</th>
              </tr>
            </thead>
            <tbody>
              {data.requests.map((r) => (
                <tr key={r.id} className="border-t border-line-soft align-top">
                  <td className="px-4 py-3 text-text">{formatDate(r.createdAt)}</td>
                  <td className="px-4 py-3 text-text">{formatDate(r.lastWorkingDate)}</td>
                  <td className="max-w-[300px] px-4 py-3 text-text">
                    {r.reason}
                    {r.decisionNote && <span className="mt-1 block text-xs text-muted">Admin note: {r.decisionNote}</span>}
                  </td>
                  <td className="px-4 py-3"><StatusBadge status={r.status} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Dialog open={showForm} title="End the partnership" onClose={() => setShowForm(false)} width={520}>
        <form onSubmit={submit} className="space-y-4 text-sm">
          {data.openOrders > 0 && (
            <p role="alert" className="m-0 rounded-lg border border-[#F2D7A6] bg-[#FDF6E9] p-3 text-text">
              You have {data.openOrders} open order(s). The Admin can approve your exit only after they are delivered or cancelled.
            </p>
          )}
          <label className="block">
            <span className="font-medium text-ink">Reason *</span>
            <textarea
              required
              value={form.reason}
              onChange={(e) => setForm({ ...form, reason: e.target.value })}
              rows={4}
              maxLength={500}
              placeholder="e.g. We are closing our office in Bhubaneswar"
              className="mt-1 w-full rounded-lg border border-line p-3 outline-none focus:border-amber"
            />
          </label>
          <label className="block">
            <span className="font-medium text-ink">Last working day *</span>
            <input
              type="date"
              required
              min={today()}
              value={form.lastWorkingDate}
              onChange={(e) => setForm({ ...form, lastWorkingDate: e.target.value })}
              className={INPUT}
            />
          </label>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setShowForm(false)}>Cancel</Button>
            <Button type="submit" variant="danger" loading={saving}>Send request</Button>
          </div>
        </form>
      </Dialog>
    </div>
  );
}
