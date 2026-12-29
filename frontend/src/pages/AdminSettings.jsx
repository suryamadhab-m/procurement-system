import { useCallback, useEffect, useState } from "react";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import { useToast } from "../components/ui/toastContext";
import { ROLE_LABELS } from "../lib/roles";
import { formatINR } from "../lib/format";
import { LoadingCard } from "../components/ui/Skeleton";

const WEIGHTS = [
  { key: "price", label: "Price", hint: "Cheapest total gets full marks" },
  { key: "rating", label: "Supplier rating", hint: "From past evaluations" },
  { key: "onTime", label: "On-time delivery", hint: "Share of orders delivered on time" },
  { key: "delivery", label: "Delivery time", hint: "Fastest lead time gets full marks" },
];
const INPUT = "h-10 w-full rounded-lg border border-line px-3 outline-none focus:border-amber";

// Admin: supplier scoring weights, supplier review limit, approval levels (amount and deadline), and escalation.
export default function AdminSettings() {
  const toast = useToast();
  const [settings, setSettings] = useState(null);
  const [weights, setWeights] = useState(null);
  const [escalation, setEscalation] = useState(true);
  const [reviewRating, setReviewRating] = useState("2.5");
  const [rules, setRules] = useState([]);
  const [saving, setSaving] = useState(false);

  const apply = (data) => {
    setSettings(data);
    setWeights({ ...data.weights });
    setEscalation(data.escalationEnabled);
    setReviewRating(String(data.reviewRating ?? "2.5"));
    setRules(data.approvalRules.map((r) => ({ ...r })));
  };

  const load = useCallback(async () => {
    try {
      apply(unwrap(await api.get("/admin/settings")));
    } catch (error) {
      toast(errorMessage(error), "error");
    }
  }, [toast]);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  if (!settings) {
    return <LoadingCard label="Loading settings" />;
  }

  const total = WEIGHTS.reduce((sum, w) => sum + Number(weights[w.key] || 0), 0);

  const saveWeights = async () => {
    if (total !== 100) {
      toast(`The weights must add up to 100 (now ${total}).`, "error");
      return;
    }
    const review = Number(reviewRating);
    if (!(review >= 1 && review <= 5)) {
      toast("The supplier review rating must be between 1 and 5.", "error");
      return;
    }
    setSaving(true);
    try {
      apply(unwrap(await api.put("/admin/settings", {
        price: Number(weights.price),
        rating: Number(weights.rating),
        onTime: Number(weights.onTime),
        delivery: Number(weights.delivery),
        escalationEnabled: escalation,
        reviewRating: review,
      })));
      toast("Settings saved. New automatic POs use these weights.");
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const saveRule = async (rule) => {
    try {
      apply(unwrap(await api.put(`/admin/settings/approval-rules/${rule.id}`, {
        minAmount: Number(rule.minAmount),
        slaHours: Number(rule.slaHours),
        active: rule.active,
      })));
      toast(`Level ${rule.level} saved. It applies to new requests.`);
    } catch (error) {
      toast(errorMessage(error), "error");
    }
  };

  const runEscalation = async () => {
    try {
      const response = await api.post("/admin/escalations/run");
      toast(response.data?.message ?? "Checked overdue approvals.");
    } catch (error) {
      toast(errorMessage(error), "error");
    }
  };

  const updateRule = (id, patch) => setRules(rules.map((r) => (r.id === id ? { ...r, ...patch } : r)));

  return (
    <div className="space-y-6">
      <PageHeader title="Settings" subtitle="Rules the system follows. Changes are recorded in the audit log." />

      <section className="rounded-xl border border-line bg-white p-5">
        <h2 className="m-0 font-display text-lg font-bold text-ink">Automatic supplier selection</h2>
        <p className="mt-1 text-sm text-muted">How much each factor counts when the system picks a supplier. Must add up to 100.</p>
        <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {WEIGHTS.map((w) => (
            <label key={w.key} className="block text-sm">
              <span className="font-medium text-ink">{w.label} (%)</span>
              <input
                type="number" min="0" max="100" step="1"
                value={weights[w.key]}
                onChange={(e) => setWeights({ ...weights, [w.key]: e.target.value })}
                className={`mt-1 ${INPUT}`}
              />
              <span className="mt-1 block text-xs text-muted">{w.hint}</span>
            </label>
          ))}
        </div>
        <div className={`mt-3 text-sm font-semibold ${total === 100 ? "text-success" : "text-danger"}`} aria-live="polite">
          Total: {total} / 100
        </div>

        <label className="mt-5 flex items-center gap-3 text-sm">
          <input type="checkbox" checked={escalation} onChange={(e) => setEscalation(e.target.checked)} className="h-4 w-4" />
          <span>
            <b className="text-ink">Escalate overdue approvals to Admin</b>
            <span className="block text-xs text-muted">Checked every 15 minutes. The approver is reminded when 75% of the time is used, and again when it is overdue.</span>
          </span>
        </label>

        <label className="mt-5 block max-w-xs text-sm">
          <span className="font-medium text-ink">Review a supplier when its rating falls below</span>
          <span className="mt-1 flex items-center gap-2">
            <input
              type="number" min="1" max="5" step="0.1"
              value={reviewRating}
              onChange={(e) => setReviewRating(e.target.value)}
              className={INPUT.replace("w-full", "w-24")}
            />
            <span className="text-muted">/ 5</span>
          </span>
          <span className="mt-1 block text-xs text-muted">Admin gets a notification after a low evaluation and decides whether to suspend.</span>
        </label>

        <div className="mt-4 flex flex-wrap gap-2">
          <Button loading={saving} onClick={saveWeights}>Save</Button>
          <Button variant="secondary" onClick={runEscalation}>Check overdue approvals now</Button>
        </div>
      </section>

      <section className="rounded-xl border border-line bg-white p-5">
        <h2 className="m-0 font-display text-lg font-bold text-ink">Approval levels</h2>
        <p className="mt-1 text-sm text-muted">
          Levels 1 and 2 check every request. Level 3 (Finance) applies from the amount you set. The deadline decides when a step is overdue and escalated.
        </p>
        <div className="mt-4 overflow-x-auto">
          <table className="w-full min-w-[640px] border-collapse text-sm">
            <thead className="text-left text-xs text-muted">
              <tr>
                <th className="py-2 pr-3 font-semibold">Level</th>
                <th className="py-2 pr-3 font-semibold">Applies from (₹)</th>
                <th className="py-2 pr-3 font-semibold">Deadline (hours)</th>
                <th className="py-2 pr-3 font-semibold">On</th>
                <th className="py-2 font-semibold" />
              </tr>
            </thead>
            <tbody>
              {rules.map((rule) => (
                <tr key={rule.id} className="border-t border-line-soft">
                  <td className="py-3 pr-3">
                    <b className="text-ink">Level {rule.level}</b>
                    <span className="block text-xs text-muted">{ROLE_LABELS[rule.approverRole] ?? rule.approverRole}</span>
                  </td>
                  <td className="py-3 pr-3">
                    {rule.level < 3 ? (
                      <span className="text-text">Every amount</span>
                    ) : (
                      <>
                        <input type="number" min="0" step="1000" value={rule.minAmount}
                          onChange={(e) => updateRule(rule.id, { minAmount: e.target.value })} className={INPUT} />
                        <span className="mt-1 block text-xs text-muted">{formatINR(rule.minAmount || 0, 0)}</span>
                      </>
                    )}
                  </td>
                  <td className="py-3 pr-3">
                    <input type="number" min="1" max="720" step="1" value={rule.slaHours}
                      onChange={(e) => updateRule(rule.id, { slaHours: e.target.value })} className={INPUT} />
                  </td>
                  <td className="py-3 pr-3">
                    <input type="checkbox" checked={rule.active} disabled={rule.level < 3}
                      onChange={(e) => updateRule(rule.id, { active: e.target.checked })} className="h-4 w-4"
                      aria-label={`Level ${rule.level} on`} />
                  </td>
                  <td className="py-3 text-right">
                    <Button variant="secondary" className="h-9" onClick={() => saveRule(rule)}>Save</Button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
