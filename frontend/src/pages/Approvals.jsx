import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { AlertCircle } from "lucide-react";
import { errorMessage } from "../api/client";
import {
    approveStep,
    listPendingApprovals,
    rejectStep,
    returnStep,
} from "../api/approvals";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import { hasAnyRole, roleLabel, ROLE_LABELS } from "../lib/roles";
import { formatINR, formatDateTime } from "../lib/format";
import DataTable from "../components/ui/DataTable";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import StatusBadge from "../components/ui/StatusBadge";
import Dialog from "../components/ui/Dialog";
import Card from "../components/ui/Card";
import DelegationPanel from "../components/approvals/DelegationPanel";

const DIALOG_TITLE = {
    approve: "Approve requisition",
    reject: "Reject requisition",
    return: "Return requisition",
};

const ACTION_LABEL = {
    approve: "approved",
    reject: "rejected",
    return: "returned",
};

export default function Approvals() {
    const navigate = useNavigate();
    const showToast = useToast();
    const me = useCurrentUser();

    const [rows, setRows] = useState([]);
    const [loading, setLoading] = useState(true);
    const [decision, setDecision] = useState(null); // { type, stepId, requisitionId, prNumber, comments }
    const [decisionBusy, setDecisionBusy] = useState(false);

    useEffect(() => {
        if (!me) return;
        setLoading(true);
        listPendingApprovals()
            .then((data) => setRows(data ?? []))
            .catch((err) => showToast(errorMessage(err), "error"))
            .finally(() => setLoading(false));
    }, [me, showToast]);

    const canAct = hasAnyRole(me, ["MANAGER", "PROCUREMENT_OFFICER", "FINANCE", "ADMIN"]);
    const totalPending = rows.length;
    const totalOverdue = rows.filter((r) => r.overdue).length;

    const openDecision = (type, step) => {
        setDecision({
            open: true,
            type,
            stepId: step.stepId,
            requisitionId: step.requisitionId,
            prNumber: step.prNumber,
            comments: "",
        });
    };

    const reload = () =>
        listPendingApprovals()
            .then((data) => setRows(data ?? []))
            .catch((err) => showToast(errorMessage(err), "error"));

    const handleDecision = async () => {
        if (!decision) return;
        const { type, stepId, comments } = decision;
        if ((type === "reject" || type === "return") && !comments.trim()) {
            return showToast(`Comments are required to ${type} this requisition`, "error");
        }

        setDecisionBusy(true);
        try {
            let result;
            if (type === "approve") {
                result = await approveStep(stepId, comments.trim() || undefined);
            } else if (type === "reject") {
                result = await rejectStep(stepId, comments.trim());
            } else {
                result = await returnStep(stepId, comments.trim());
            }
            showToast(`Requisition ${result.prNumber} ${ACTION_LABEL[type]}`, "success");
            setDecision(null);
            reload();
        } catch (err) {
            showToast(errorMessage(err), "error");
        } finally {
            setDecisionBusy(false);
        }
    };

    // Six compact columns so the table fits a laptop screen without sideways scrolling
    const columns = useMemo(
        () => [
            {
                key: "prNumber",
                header: "Requisition",
                sortable: true,
                render: (r) => (
                    <div className="min-w-0">
                        <div className="font-mono text-sm font-semibold text-ink">{r.prNumber}</div>
                        <div className="max-w-[16rem] truncate text-xs text-muted" title={r.title}>
                            {r.title}
                        </div>
                        {r.onBehalfOf && (
                            <span className="mt-1 inline-block rounded-full bg-[#E8EEF9] px-2 py-0.5 text-xs font-semibold text-[#1E3A8A]">
                                For {r.onBehalfOf}
                            </span>
                        )}
                        {r.escalatedToMe && (
                            <span className="mt-1 inline-block rounded-full bg-danger/10 px-2 py-0.5 text-xs font-semibold text-danger">
                                Escalated to you
                            </span>
                        )}
                    </div>
                ),
            },
            {
                key: "requesterName",
                header: "Requested by",
                sortable: true,
                render: (r) => (
                    <div>
                        <div className="text-text">{r.requesterName}</div>
                        <div className="text-xs text-muted">{r.department}</div>
                    </div>
                ),
            },
            {
                key: "totalAmount",
                header: "Amount",
                align: "right",
                sortable: true,
                render: (r) => (
                    <span className="whitespace-nowrap font-semibold tabular-nums">{formatINR(r.totalAmount)}</span>
                ),
            },
            {
                key: "approvalLevel",
                header: "Level",
                sortable: true,
                render: (r) => (
                    <div className="space-y-1">
                        <div className="whitespace-nowrap text-sm text-text">
                            Level {r.approvalLevel} · {ROLE_LABELS[r.approverRole] ?? r.approverRole}
                        </div>
                        <StatusBadge status={r.priority} />
                    </div>
                ),
            },
            {
                key: "dueAt",
                header: "Due",
                sortable: true,
                render: (r) => (
                    <div className="space-y-1">
                        <div className={`whitespace-nowrap text-sm ${r.overdue ? "font-semibold text-danger" : "text-muted"}`}>
                            {formatDateTime(r.dueAt)}
                        </div>
                        {r.overdue && (
                            <span className="inline-flex items-center gap-1 rounded-full bg-danger/10 px-2 py-0.5 text-xs font-semibold text-danger">
                <AlertCircle size={12} /> {r.escalated ? "Overdue · escalated" : "Overdue"}
              </span>
                        )}
                    </div>
                ),
            },
            {
                key: "actions",
                header: "Actions",
                align: "right",
                sortable: false,
                render: (r) => (
                    // stopPropagation: a button click should not also open the requisition
                    <div className="flex justify-end gap-1.5" onClick={(e) => e.stopPropagation()}>
                        <Button variant="success" onClick={() => openDecision("approve", r)} className="h-9 px-3">
                            Approve
                        </Button>
                        <Button variant="danger" onClick={() => openDecision("reject", r)} className="h-9 px-3">
                            Reject
                        </Button>
                        <Button variant="secondary" onClick={() => openDecision("return", r)} className="h-9 px-3">
                            Return
                        </Button>
                    </div>
                ),
            },
        ],
        []
    );

    // Not available to non-approver roles
    if (!canAct) {
        return (
            <div className="space-y-6 p-6">
                <PageHeader title="Approvals" subtitle="Requisitions waiting for your decision" />
                <Card className="p-6 text-center">
                    <AlertCircle className="mx-auto mb-3 h-12 w-12 text-muted" />
                    <h3 className="font-bold text-ink">Not available to your role</h3>
                    <p className="text-muted">
                        Approval queues are for Managers, Procurement Officers, Finance and Admin.
                    </p>
                </Card>
            </div>
        );
    }

    return (
        <div className="space-y-6 p-6">
            <PageHeader
                title="Approvals"
                subtitle={`${totalPending} pending${totalOverdue > 0 ? `, ${totalOverdue} overdue` : ""}`}
                actions={
                    <Button variant="secondary" onClick={reload}>
                        Refresh
                    </Button>
                }
            />

            <DelegationPanel onChanged={reload} />

            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                <Card className="p-4">
                    <div className="text-xs text-muted">Pending</div>
                    <div className="mt-1 font-display text-xl font-bold text-ink">{totalPending}</div>
                </Card>
                <Card className="p-4">
                    <div className="text-xs text-muted">Overdue</div>
                    <div className="mt-1 font-display text-xl font-bold text-danger">{totalOverdue}</div>
                </Card>
                <Card className="p-4">
                    <div className="text-xs text-muted">Your role</div>
                    <div className="mt-1 font-medium text-ink">{roleLabel(me) || "—"}</div>
                </Card>
                <Card className="p-4">
                    <div className="text-xs text-muted">Can decide</div>
                    <div className="mt-1 font-medium text-ink">{canAct ? "Yes" : "No"}</div>
                </Card>
            </div>

            <div className="rounded-2xl border border-line bg-white p-2">
                <DataTable
                    columns={columns}
                    rows={rows}
                    loading={loading}
                    rowKey="stepId"
                    onRowClick={(r) => navigate(`/requisitions/${r.requisitionId}`)}
                    emptyTitle="No pending approvals"
                    emptyText={totalOverdue > 0 ? "All clear — nothing overdue" : "Nothing awaiting your decision"}
                    minWidth={760}
                />
            </div>

            <Dialog
                open={!!decision}
                title={DIALOG_TITLE[decision?.type]}
                onClose={() => setDecision(null)}
                footer={
                    <>
                        <Button variant="secondary" onClick={() => setDecision(null)}>
                            Cancel
                        </Button>
                        <Button
                            onClick={handleDecision}
                            loading={decisionBusy}
                            disabled={decisionBusy}
                        >
                            {decision?.type === "approve"
                                ? "Approve"
                                : decision?.type === "reject"
                                    ? "Reject"
                                    : "Return"}
                        </Button>
                    </>
                }
            >
                <div className="space-y-3">
                    <p className="text-sm text-muted">
                        Requisition <span className="font-mono font-semibold text-ink">{decision?.prNumber}</span>
                    </p>
                    <label className="mb-1 block text-sm font-medium text-text">
                        Comments{decision?.type === "approve" ? " (optional)" : " (required)"}
                    </label>
                    <textarea
                        value={decision?.comments ?? ""}
                        onChange={(e) =>
                            setDecision((prev) => (prev ? { ...prev, comments: e.target.value } : prev))
                        }
                        rows={3}
                        className="w-full rounded-xl border border-line bg-white px-4 py-3 text-sm outline-none focus:border-amber"
                        placeholder={decision?.type === "approve" ? "Optional comment…" : "Explain why…"}
                    />
                    {(decision?.type === "reject" || decision?.type === "return") && (
                        <p className="text-xs text-danger">
                            Please explain why this requisition cannot proceed.
                        </p>
                    )}
                </div>
            </Dialog>
        </div>
    );
}