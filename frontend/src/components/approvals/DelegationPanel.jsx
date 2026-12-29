import { useCallback, useEffect, useState } from "react";
import { CalendarOff } from "lucide-react";
import api, { errorMessage, unwrap } from "../../api/client";
import Button from "../ui/Button";
import Dialog from "../ui/Dialog";
import { useToast } from "../ui/toastContext";
import { formatDate } from "../../lib/format";

const INPUT = "mt-1 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber";
const today = () => new Date().toISOString().slice(0, 10);

// Approvals page: "Away? Hand over approvals" + who is covering for whom.
export default function DelegationPanel({ onChanged }) {
  const toast = useToast();
  const [data, setData] = useState({ given: [], received: [], candidates: [] });
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState({ toUserId: "", startDate: today(), endDate: today(), reason: "" });
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      setData(unwrap(await api.get("/delegations")));
    } catch {
      // panel is optional; the approval list still works
    }
  }, []);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  const current = (list) => list.filter((d) => d.active && d.endDate >= today());
  const given = current(data.given);
  const received = current(data.received);

  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    try {
      await api.post("/delegations", { ...form, toUserId: Number(form.toUserId), reason: form.reason || null });
      toast("Your approvals are handed over for those dates.");
      setOpen(false);
      await load();
      onChanged?.();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const cancel = async (id) => {
    try {
      await api.post(`/delegations/${id}/cancel`);
      toast("Delegation cancelled.");
      await load();
      onChanged?.();
    } catch (error) {
      toast(errorMessage(error), "error");
    }
  };

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line bg-white p-4 text-sm">
      <div className="space-y-1 text-text">
        {given.length === 0 && received.length === 0 && (
          <span className="text-muted">Going on leave? Hand your approvals to a colleague so nothing waits.</span>
        )}
        {given.map((d) => (
          <div key={d.id} className="flex flex-wrap items-center gap-2">
            <span>
              <b className="text-ink">{d.toUserName}</b> covers your approvals {formatDate(d.startDate)} – {formatDate(d.endDate)}
            </span>
            <button type="button" onClick={() => cancel(d.id)} className="text-xs font-semibold text-danger underline">
              Cancel
            </button>
          </div>
        ))}
        {received.map((d) => (
          <div key={d.id}>
            You cover <b className="text-ink">{d.fromUserName}</b>'s approvals {formatDate(d.startDate)} – {formatDate(d.endDate)}
          </div>
        ))}
      </div>
      <Button variant="secondary" icon={CalendarOff} onClick={() => setOpen(true)} disabled={data.candidates.length === 0}>
        Hand over approvals
      </Button>

      <Dialog open={open} title="Hand over your approvals" onClose={() => setOpen(false)} width={500}>
        <form onSubmit={save} className="space-y-4 text-sm">
          <label className="block">
            <span className="font-medium text-ink">Colleague *</span>
            <select required value={form.toUserId} onChange={(e) => setForm({ ...form, toUserId: e.target.value })} className={INPUT}>
              <option value="">Choose…</option>
              {data.candidates.map((c) => (
                <option key={c.id} value={c.id}>{c.fullName}{c.department ? ` · ${c.department}` : ""}</option>
              ))}
            </select>
            <span className="mt-1 block text-xs text-muted">Colleagues with the same approver role, or an Admin.</span>
          </label>
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block">
              <span className="font-medium text-ink">From *</span>
              <input type="date" required min={today()} value={form.startDate}
                onChange={(e) => setForm({ ...form, startDate: e.target.value })} className={INPUT} />
            </label>
            <label className="block">
              <span className="font-medium text-ink">To *</span>
              <input type="date" required min={form.startDate} value={form.endDate}
                onChange={(e) => setForm({ ...form, endDate: e.target.value })} className={INPUT} />
            </label>
          </div>
          <label className="block">
            <span className="font-medium text-ink">Reason (optional)</span>
            <input value={form.reason} maxLength={200} placeholder="e.g. On leave"
              onChange={(e) => setForm({ ...form, reason: e.target.value })} className={INPUT} />
          </label>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setOpen(false)}>Cancel</Button>
            <Button type="submit" loading={saving}>Hand over</Button>
          </div>
        </form>
      </Dialog>
    </div>
  );
}
