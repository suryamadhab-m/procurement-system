import { useCallback, useEffect, useState } from "react";
import api, { errorMessage, unwrap } from "../../api/client";
import Button from "../ui/Button";
import Dialog from "../ui/Dialog";
import StatusBadge from "../ui/StatusBadge";
import FilterChips from "../ui/FilterChips";
import { useToast } from "../ui/toastContext";
import { formatDate } from "../../lib/format";

const FILTERS = [
  { value: "PENDING", label: "Pending" },
  { value: "", label: "All" },
];

// Suppliers → "Exit requests" tab. Admin approves or rejects; Procurement can only look.
export default function ExitRequestsPanel({ canDecide, onChanged }) {
  const toast = useToast();
  const [filter, setFilter] = useState("PENDING");
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [deciding, setDeciding] = useState(null); // { request, action: "approve" | "reject" }
  const [note, setNote] = useState("");
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const response = await api.get("/supplier-exits", { params: filter ? { status: filter } : {} });
      setRequests(unwrap(response) || []);
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }, [filter, toast]);

  useEffect(() => {
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load]);

  const decide = async () => {
    if (deciding.action === "reject" && !note.trim()) {
      toast("Please write why the request is rejected.", "error");
      return;
    }
    setSaving(true);
    try {
      await api.post(`/supplier-exits/${deciding.request.id}/${deciding.action}`, { note: note.trim() || null });
      toast(deciding.action === "approve" ? "Partnership ended. The supplier is now inactive." : "Request rejected.");
      setDeciding(null);
      setNote("");
      await load();
      onChanged?.();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="m-0 text-sm text-muted">
          Suppliers who asked to end the partnership. Approval is possible only when they have no open orders.
        </p>
        <FilterChips options={FILTERS} value={filter} onChange={setFilter} />
      </div>

      {loading ? (
        <div className="rounded-xl border border-line bg-white p-6 text-sm text-muted">Loading requests…</div>
      ) : requests.length === 0 ? (
        <div className="rounded-xl border border-line bg-white p-6 text-sm text-muted">No exit requests.</div>
      ) : (
        <div className="overflow-x-auto rounded-xl border border-line bg-white">
          <table className="w-full min-w-[760px] border-collapse text-sm">
            <thead className="bg-[#FBF7EF] text-left text-xs text-muted">
              <tr>
                <th className="px-4 py-3 font-semibold">Supplier</th>
                <th className="px-4 py-3 font-semibold">Reason</th>
                <th className="px-4 py-3 font-semibold">Last working day</th>
                <th className="px-4 py-3 font-semibold">Open orders</th>
                <th className="px-4 py-3 font-semibold">Status</th>
                <th className="px-4 py-3 text-right font-semibold">Action</th>
              </tr>
            </thead>
            <tbody>
              {requests.map((request) => (
                <tr key={request.id} className="border-t border-line-soft align-top">
                  <td className="px-4 py-3">
                    <span className="block font-semibold text-ink">{request.supplierName}</span>
                    <span className="text-xs text-muted">{request.supplierCode} · asked {formatDate(request.createdAt)}</span>
                  </td>
                  <td className="max-w-[260px] px-4 py-3 text-text">
                    {request.reason}
                    {request.decisionNote && (
                      <span className="mt-1 block text-xs text-muted">Admin note: {request.decisionNote}</span>
                    )}
                  </td>
                  <td className="px-4 py-3 text-text">{formatDate(request.lastWorkingDate)}</td>
                  <td className="px-4 py-3">
                    {request.openOrders > 0 ? (
                      <span className="font-semibold text-[#7A1F12]">{request.openOrders} open</span>
                    ) : (
                      <span className="text-text">None</span>
                    )}
                  </td>
                  <td className="px-4 py-3"><StatusBadge status={request.status} /></td>
                  <td className="px-4 py-3 text-right">
                    {canDecide && request.status === "PENDING" ? (
                      <div className="flex justify-end gap-2">
                        <Button variant="secondary" className="h-9" onClick={() => { setNote(""); setDeciding({ request, action: "reject" }); }}>
                          Reject
                        </Button>
                        <Button className="h-9" onClick={() => { setNote(""); setDeciding({ request, action: "approve" }); }}>
                          Approve
                        </Button>
                      </div>
                    ) : (
                      <span className="text-xs text-muted">{request.status === "PENDING" ? "Admin decides" : "—"}</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Dialog
        open={Boolean(deciding)}
        title={deciding?.action === "approve" ? "End the partnership?" : "Reject the exit request"}
        onClose={() => setDeciding(null)}
        footer={
          <>
            <Button variant="secondary" onClick={() => setDeciding(null)}>Cancel</Button>
            <Button variant={deciding?.action === "approve" ? "danger" : "primary"} loading={saving} onClick={decide}>
              {deciding?.action === "approve" ? "Approve and end partnership" : "Reject request"}
            </Button>
          </>
        }
      >
        {deciding && (
          <div className="space-y-3 text-sm text-text">
            <p className="m-0">
              <b className="text-ink">{deciding.request.supplierName}</b>
              {deciding.action === "approve"
                ? " will become inactive: it gets no new orders and its catalog is switched off. Past orders and invoices stay."
                : " stays an active supplier."}
            </p>
            {deciding.action === "approve" && deciding.request.openOrders > 0 && (
              <p role="alert" className="m-0 rounded-lg border border-red-200 bg-red-50 p-3 text-red-700">
                This supplier still has {deciding.request.openOrders} open order(s). They must be delivered or cancelled first.
              </p>
            )}
            <label className="block">
              <span className="font-medium text-ink">Note {deciding.action === "reject" ? "*" : "(optional)"}</span>
              <textarea
                value={note}
                onChange={(event) => setNote(event.target.value)}
                rows={3}
                maxLength={500}
                className="mt-1 w-full rounded-lg border border-line p-3 outline-none focus:border-amber"
              />
            </label>
          </div>
        )}
      </Dialog>
    </div>
  );
}
