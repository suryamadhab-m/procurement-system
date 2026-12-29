import { useEffect, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import { X, Send, ChevronRight, CheckCircle, AlertCircle, Clock, User, FileText, Wallet, Calendar, AlertTriangle, Ban, Scale } from "lucide-react";
import { errorMessage } from "../api/client";
import { getRequisition, submitRequisition, cancelRequisition } from "../api/requisitions";
import { getApprovalHistory } from "../api/approvals";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import { formatINR, formatDate, formatDateTime } from "../lib/format";
import PageHeader from "../components/ui/PageHeader";
import JourneyTimeline from "../components/ui/JourneyTimeline";
import Button from "../components/ui/Button";
import Card from "../components/ui/Card";
import StatusBadge from "../components/ui/StatusBadge";
import Dialog from "../components/ui/Dialog";

// Look of each approval step in the stepper (uses only our theme colours).
const STEP_LOOK = {
  WAITING:   { bg: "bg-line-soft",  text: "text-muted",  icon: Clock },
  PENDING:   { bg: "bg-amber/15",   text: "text-amber-dark", icon: Clock },
  APPROVED:  { bg: "bg-success/10", text: "text-success", icon: CheckCircle },
  REJECTED:  { bg: "bg-danger/10",  text: "text-danger",  icon: AlertCircle },
  RETURNED:  { bg: "bg-ink/10",     text: "text-ink",     icon: AlertTriangle },
  SKIPPED:   { bg: "bg-line-soft",  text: "text-muted",   icon: Ban },
  ESCALATED: { bg: "bg-danger/10",  text: "text-danger",  icon: AlertTriangle },
};

// "PROCUREMENT_OFFICER" -> "PROCUREMENT OFFICER" so it can wrap at the space
const formatRole = (role) => (role ? role.replace(/_/g, " ") : "");

export default function RequisitionDetail() {
  const { id } = useParams();
  const navigate = useNavigate();
  const showToast = useToast();
  const me = useCurrentUser(); // set by Layout: me.id, me.fullName, me.roles

  const [requisition, setRequisition] = useState(null);
  const [steps, setSteps] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [showCancel, setShowCancel] = useState(false);

  // Load the requisition and its approval history
  useEffect(() => {
    if (!me) return;
    setLoading(true);
    Promise.all([getRequisition(Number(id)), getApprovalHistory(Number(id))])
      .then(([req, history]) => {
        setRequisition(req);
        setSteps(history || []);
      })
      .catch((err) => showToast(errorMessage(err), "error"))
      .finally(() => setLoading(false));
  }, [me, id, showToast]);

  // Reload the stepper after submit / cancel
  const reloadSteps = () =>
    getApprovalHistory(Number(id)).then((h) => setSteps(h || [])).catch(() => {});

  const handleSubmit = async () => {
    setBusy(true);
    try {
      const updated = await submitRequisition(Number(id));
      setRequisition(updated);
      showToast("Requisition submitted for approval");
      reloadSteps();
    } catch (err) {
      showToast(errorMessage(err), "error");
    } finally {
      setBusy(false);
    }
  };

  const handleCancel = async () => {
    setBusy(true);
    try {
      const updated = await cancelRequisition(Number(id));
      setRequisition(updated);
      setShowCancel(false);
      showToast("Requisition cancelled");
      reloadSteps();
    } catch (err) {
      showToast(errorMessage(err), "error");
    } finally {
      setBusy(false);
    }
  };

  // ---------- loading / not found ----------
  if (loading) {
    return (
      <div className="space-y-6 p-6">
        <PageHeader title="Loading…" subtitle="Fetching requisition details" />
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
          {[1, 2, 3, 4].map((i) => (
            <Card key={i}><div className="shimmer h-16 rounded-lg" /></Card>
          ))}
        </div>
        <Card><div className="shimmer h-72 rounded-lg" /></Card>
      </div>
    );
  }

  if (!requisition) {
    return (
      <div className="space-y-4 p-6 text-center">
        <AlertCircle className="mx-auto h-16 w-16 text-muted" />
        <h2 className="text-xl font-bold text-ink">Requisition not found</h2>
        <Button variant="secondary" onClick={() => navigate("/requisitions")}>Back to list</Button>
      </div>
    );
  }

  // ---------- what this user may do (backend enforces it too) ----------
  const isOwner = requisition.requesterName === me?.fullName;
  const canSubmit = isOwner && ["DRAFT", "RETURNED"].includes(requisition.status);
  const canCancel = isOwner && ["DRAFT", "RETURNED", "PENDING_MANAGER"].includes(requisition.status);
  // Approved but no PO yet (e.g. no catalog supplier had it in stock): Procurement can ask suppliers to quote
  const canRequestQuotes = requisition.status === "APPROVED"
    && Boolean(me?.roles?.some((r) => r === "PROCUREMENT_OFFICER" || r === "ADMIN"));

  return (
    <div className="space-y-6 p-6">
      <PageHeader
        title={`PR ${requisition.prNumber}`}
        subtitle={requisition.title}
        actions={
          <>
            <Button variant="secondary" onClick={() => navigate("/requisitions")}>Back</Button>
            {canSubmit && (
              <Button icon={Send} onClick={handleSubmit} loading={busy}>Submit for approval</Button>
            )}
            {canRequestQuotes && (
              <Button icon={Scale} onClick={() => navigate(`/quotations?pr=${requisition.id}`)}>Request quotations</Button>
            )}
            {canCancel && (
              <Button variant="danger" icon={X} onClick={() => setShowCancel(true)} disabled={busy}>Cancel</Button>
            )}
          </>
        }
      />

      {/* Key facts */}
      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
        <Card className="p-4">
          <div className="text-xs text-muted">Status</div>
          <div className="mt-1"><StatusBadge status={requisition.status} /></div>
        </Card>
        <Card className="p-4">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-amber/10">
              <Wallet className="h-5 w-5 text-amber-dark" />
            </div>
            <div>
              <div className="text-xs text-muted">Total amount</div>
              <div className="font-display text-xl font-bold tabular-nums text-ink">{formatINR(requisition.totalAmount)}</div>
            </div>
          </div>
        </Card>
        <Card className="p-4">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-ink/10">
              <Calendar className="h-5 w-5 text-ink" />
            </div>
            <div>
              <div className="text-xs text-muted">Needed by</div>
              <div className="font-medium text-ink">{formatDate(requisition.neededBy)}</div>
            </div>
          </div>
        </Card>
        <Card className="p-4">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-ink/10">
              <FileText className="h-5 w-5 text-ink" />
            </div>
            <div>
              <div className="text-xs text-muted">Items</div>
              <div className="font-medium text-ink">{requisition.items?.length ?? 0}</div>
            </div>
          </div>
        </Card>
      </div>

      {/* Whole journey: approvals → PO → delivery → payment (reloads when the status changes) */}
      <JourneyTimeline
        key={`${requisition.id}-${requisition.status}`}
        requisitionId={requisition.id}
        showPoLink={Boolean(me?.roles?.some((r) => ["PROCUREMENT_OFFICER", "FINANCE", "ADMIN"].includes(r)))}
      />

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          {/* Details */}
          <Card className="space-y-6 p-6">
            <h3 className="m-0 font-display text-lg font-bold text-ink">Details</h3>
            <div className="grid gap-4 md:grid-cols-2">
              <Field label="PR number"><span className="font-mono font-semibold text-ink">{requisition.prNumber}</span></Field>
              <Field label="Department">{requisition.department || "—"}</Field>
              <Field label="Category">{requisition.category || "—"}</Field>
              <Field label="Priority"><StatusBadge status={requisition.priority} /></Field>
              <Field label="Requested by">{requisition.requesterName || "—"}</Field>
              <Field label="Created on">{formatDateTime(requisition.createdAt)}</Field>
              {requisition.submittedAt && (
                <Field label="Submitted on">{formatDateTime(requisition.submittedAt)}</Field>
              )}
            </div>
            <div className="border-t border-line-soft pt-4">
              <div className="mb-1 text-xs text-muted">Justification</div>
              <p className="m-0 whitespace-pre-wrap text-text">{requisition.justification}</p>
            </div>
          </Card>

          {/* Items */}
          <Card className="p-6">
            <h3 className="m-0 mb-4 font-display text-lg font-bold text-ink">Items</h3>
            <div className="overflow-x-auto">
              <table className="w-full border-collapse text-sm">
                <thead>
                  <tr className="border-b border-line-soft text-left text-xs text-muted">
                    <th className="px-3 py-2">Item</th>
                    <th className="px-3 py-2">Specification</th>
                    <th className="px-3 py-2 text-right">Qty</th>
                    <th className="px-3 py-2">Unit</th>
                    <th className="px-3 py-2 text-right">Unit price</th>
                    <th className="px-3 py-2 text-right">Line total</th>
                  </tr>
                </thead>
                <tbody>
                  {requisition.items?.map((item, idx) => (
                    <tr key={item.id ?? idx} className="border-b border-line-soft last:border-0">
                      <td className="px-3 py-3 font-medium text-ink">{item.itemName}</td>
                      <td className="max-w-xs truncate px-3 py-3 text-muted">{item.specification || "—"}</td>
                      <td className="px-3 py-3 text-right tabular-nums">{Number(item.quantity).toLocaleString("en-IN")}</td>
                      <td className="px-3 py-3 text-muted">{item.unit}</td>
                      <td className="px-3 py-3 text-right tabular-nums">{formatINR(item.estimatedUnitPrice)}</td>
                      <td className="px-3 py-3 text-right font-semibold tabular-nums">
                        {formatINR(item.lineTotal ?? Number(item.quantity) * Number(item.estimatedUnitPrice))}
                      </td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr className="border-t-2 border-line">
                    <td colSpan={5} className="px-3 py-3 text-right font-bold text-ink">Grand total</td>
                    <td className="px-3 py-3 text-right font-display text-xl font-bold tabular-nums text-ink">
                      {formatINR(requisition.totalAmount)}
                    </td>
                  </tr>
                </tfoot>
              </table>
            </div>
          </Card>
        </div>

        {/* Approval history stepper */}
        <div className="min-w-0">
          <Card className="space-y-4 p-6">
            <h3 className="m-0 flex items-center gap-2 font-display text-lg font-bold text-ink">
              <ChevronRight className="h-5 w-5 text-amber" />
              Approval history
            </h3>

            {steps.length === 0 ? (
              <div className="py-8 text-center text-muted">
                <Clock className="mx-auto mb-3 h-12 w-12 opacity-30" />
                <p className="m-0 text-sm">No approval steps yet</p>
                {requisition.status === "DRAFT" && (
                  <p className="mt-1 text-xs">Submit for approval to start the workflow</p>
                )}
              </div>
            ) : (
              <div className="space-y-4">
                {steps.map((step, idx) => {
                  const look = STEP_LOOK[step.status] ?? STEP_LOOK.PENDING;
                  const Icon = look.icon;
                  const isLast = idx === steps.length - 1;
                  const who = step.actedByName || step.assignedToName;

                  return (
                    <div key={step.stepId} className="relative">
                      {!isLast && <div className="absolute left-5 top-10 bottom-[-16px] w-0.5 bg-line-soft" />}
                      <div className="relative pl-14">
                        <div className={`absolute left-0 top-0 z-10 flex h-10 w-10 items-center justify-center rounded-full border-4 border-white shadow-sm ${look.bg} ${look.text}`}>
                          <Icon className="h-5 w-5" />
                        </div>
                        <div className={`min-w-0 rounded-xl p-3 ${look.bg}`}>
                          {/* FIX: text column can shrink/wrap (min-w-0 flex-1); badge never shrinks (shrink-0) */}
                          <div className="flex items-start justify-between gap-3">
                            <div className="min-w-0 flex-1">
                              <div className="break-words font-semibold text-ink">
                                Level {step.approvalLevel} · {formatRole(step.approverRole)}
                              </div>
                              <div className="mt-0.5 text-sm text-muted">
                                {who ? (
                                  <>
                                    <User className="mr-1 inline-block h-3.5 w-3.5" />
                                    {who}
                                  </>
                                ) : (
                                  <span className="text-amber-dark">Awaiting approver</span>
                                )}
                              </div>
                              {step.actedAt ? (
                                <div className="mt-1 text-xs text-muted">Actioned: {formatDateTime(step.actedAt)}</div>
                              ) : step.dueAt && step.status === "PENDING" ? (
                                <div className={`mt-1 text-xs ${step.overdue ? "font-semibold text-danger" : "text-muted"}`}>
                                  Due: {formatDateTime(step.dueAt)}{step.overdue ? " (overdue)" : ""}
                                </div>
                              ) : null}
                            </div>
                            <div className="shrink-0 whitespace-nowrap">
                              <StatusBadge status={step.status} />
                            </div>
                          </div>
                          {step.comments && (
                            <div className="mt-3 break-words rounded-lg bg-white/60 p-2 text-sm text-text">
                              <span className="font-medium text-muted">Comment:</span> {step.comments}
                            </div>
                          )}
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </Card>
        </div>
      </div>

      {/* Cancel confirmation */}
      <Dialog
        open={showCancel}
        title="Cancel requisition?"
        onClose={() => setShowCancel(false)}
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowCancel(false)} disabled={busy}>Keep it</Button>
            <Button variant="danger" onClick={handleCancel} loading={busy}>Yes, cancel</Button>
          </>
        }
      >
        <p className="m-0 text-sm text-text">
          PR {requisition.prNumber} will be cancelled and any pending approval steps skipped. This cannot be undone.
        </p>
      </Dialog>
    </div>
  );
}

function Field({ label, children }) {
  return (
    <div>
      <div className="mb-1 text-xs text-muted">{label}</div>
      <div className="font-medium text-text">{children}</div>
    </div>
  );
}