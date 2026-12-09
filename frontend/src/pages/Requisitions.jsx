import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Plus, X, Search } from "lucide-react";
import { errorMessage } from "../api/client";
import { listRequisitions } from "../api/requisitions";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import { hasAnyRole } from "../lib/roles";
import { formatINR, formatDate } from "../lib/format";
import DataTable from "../components/ui/DataTable";
import FilterChips from "../components/ui/FilterChips";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import StatusBadge from "../components/ui/StatusBadge";

// Filter buttons above the table ("" = all statuses)
const STATUS_OPTIONS = [
  { value: "", label: "All" },
  { value: "DRAFT", label: "Draft" },
  { value: "PENDING_MANAGER", label: "Pending manager" },
  { value: "PENDING_PROCUREMENT", label: "Pending procurement" },
  { value: "PENDING_FINANCE", label: "Pending finance" },
  { value: "APPROVED", label: "Approved" },
  { value: "REJECTED", label: "Rejected" },
  { value: "RETURNED", label: "Returned" },
  { value: "CANCELLED", label: "Cancelled" },
];

export default function Requisitions() {
  const navigate = useNavigate();
  const showToast = useToast();
  const me = useCurrentUser(); // from Layout

  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("");
  const [search, setSearch] = useState("");

  // Load whenever the status filter changes (the backend decides what this user may see)
  useEffect(() => {
    if (!me) return;
    setLoading(true);
    listRequisitions(me.id, statusFilter || undefined)
      .then((data) => setRows(data ?? []))
      .catch((err) => showToast(errorMessage(err), "error"))
      .finally(() => setLoading(false));
  }, [me, statusFilter, showToast]);

  // Client-side search on PR number, title, department and category
  const filteredRows = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return rows;
    return rows.filter((r) =>
      [r.prNumber, r.title, r.department, r.category].some((v) => v?.toLowerCase().includes(q))
    );
  }, [rows, search]);

  const columns = useMemo(
    () => [
      {
        key: "prNumber",
        header: "PR #",
        sortable: true,
        render: (r) => <span className="font-mono font-semibold text-ink">{r.prNumber}</span>,
      },
      {
        key: "title",
        header: "Title",
        sortable: true,
        render: (r) => <div className="max-w-xs truncate font-medium text-text">{r.title}</div>,
      },
      {
        key: "department",
        header: "Dept",
        sortable: true,
        render: (r) => <span className="text-muted">{r.department}</span>,
      },
      {
        key: "category",
        header: "Category",
        sortable: true,
        render: (r) => <span className="text-muted">{r.category}</span>,
      },
      {
        key: "totalAmount",
        header: "Total (₹)",
        align: "right",
        sortable: true,
        render: (r) => <span className="font-semibold tabular-nums">{formatINR(r.totalAmount)}</span>,
      },
      {
        key: "priority",
        header: "Priority",
        sortable: true,
        render: (r) => <StatusBadge status={r.priority ?? "MEDIUM"} />,
      },
      {
        key: "status",
        header: "Status",
        sortable: true,
        render: (r) => <StatusBadge status={r.status} />,
      },
      {
        key: "neededBy",
        header: "Needed by",
        align: "right",
        sortable: true,
        render: (r) => <span className="whitespace-nowrap text-muted">{formatDate(r.neededBy)}</span>,
      },
    ],
    []
  );

  const isEmployee = hasAnyRole(me, ["EMPLOYEE"]);
  const hasActiveFilters = statusFilter || search;

  return (
    <div className="space-y-6 p-6">
      <PageHeader
        title="Requisitions"
        subtitle={isEmployee ? "Your purchase requests" : "All purchase requests"}
        actions={
          <>
            {hasActiveFilters && (
              <Button
                variant="secondary"
                icon={X}
                onClick={() => {
                  setStatusFilter("");
                  setSearch("");
                }}
              >
                Clear filters
              </Button>
            )}
            <Button icon={Plus} onClick={() => navigate("/requisitions/new")}>
              New requisition
            </Button>
          </>
        }
      />

      <div className="flex flex-wrap items-center justify-between gap-4">
        <FilterChips options={STATUS_OPTIONS} value={statusFilter} onChange={setStatusFilter} />
        <label className="relative">
          <Search size={16} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search PR, title, dept…"
            className="h-10 w-64 rounded-xl border border-line bg-white pl-9 pr-3 text-sm outline-none focus:border-amber"
          />
        </label>
      </div>

      <div className="rounded-2xl border border-line bg-white p-2">
        <DataTable
          columns={columns}
          rows={filteredRows}
          loading={loading}
          rowKey="id"
          onRowClick={(row) => navigate(`/requisitions/${row.id}`)}
          emptyTitle="No requisitions found"
          emptyText={hasActiveFilters ? "Try changing the filters" : 'Click "New requisition" to create one'}
          minWidth={960}
        />
      </div>
    </div>
  );
}