import { useEffect, useMemo, useState } from "react";
import { AlertTriangle, Search, X } from "lucide-react";
import { errorMessage } from "../api/client";
import api, { unwrap } from "../api/client";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import { hasAnyRole } from "../lib/roles";
import { formatDateTime } from "../lib/format";
import DataTable from "../components/ui/DataTable";
import FilterChips from "../components/ui/FilterChips";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import StatusBadge from "../components/ui/StatusBadge";
import Card from "../components/ui/Card";

const ENTITY_TYPES = [
  { value: "", label: "All" },
  { value: "REQUISITION", label: "Requisition" },
  { value: "PURCHASE_ORDER", label: "Purchase order" },
  { value: "SUPPLIER", label: "Supplier" },
  { value: "USER", label: "User" },
  { value: "APPROVAL_STEP", label: "Approval step" },
  { value: "BUDGET", label: "Budget" },
];

export default function AuditLog() {
  const showToast = useToast();
  const me = useCurrentUser();

  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(false);
  const [entityType, setEntityType] = useState("");
  const [entityId, setEntityId] = useState("");
  const [hasSearched, setHasSearched] = useState(false);

  // Only ADMIN and FINANCE may view audit logs
  const canView = hasAnyRole(me, ["ADMIN", "FINANCE"]);

  const fetchLogs = async () => {
    if (!entityType || !entityId) return;
    setLoading(true);
    try {
      const res = await api.get("/audit-logs", {
        params: { entityType: entityType.toUpperCase(), entityId: Number(entityId) },
      });
      setRows(unwrap(res) ?? []);
    } catch (err) {
      showToast(errorMessage(err), "error");
    } finally {
      setLoading(false);
    }
  };

  const handleSearch = (e) => {
    e.preventDefault();
    if (entityType && entityId) {
      setHasSearched(true);
      fetchLogs();
    }
  };

  const handleClear = () => {
    setEntityType("");
    setEntityId("");
    setRows([]);
    setHasSearched(false);
  };

  const columns = useMemo(
    () => [
      {
        key: "id",
        header: "ID",
        align: "right",
        sortable: true,
        render: (r) => <span className="font-mono text-sm text-ink">{r.id}</span>,
      },
      {
        key: "createdAt",
        header: "When",
        align: "right",
        sortable: true,
        render: (r) => (
          <span className="whitespace-nowrap text-right text-sm text-muted">
            {formatDateTime(r.createdAt)}
          </span>
        ),
      },
      {
        key: "performedByName",
        header: "Actor",
        sortable: true,
        render: (r) => <span className="font-medium text-text">{r.performedByName ?? "—"}</span>,
      },
      {
        key: "entityType",
        header: "Entity",
        sortable: true,
        render: (r) => (
          <StatusBadge status={r.entityType?.toUpperCase() ?? "—"} />
        ),
      },
      {
        key: "entityId",
        header: "Entity ID",
        align: "center",
        sortable: true,
        render: (r) => <span className="font-mono text-sm text-text">{r.entityId}</span>,
      },
      {
        key: "action",
        header: "Action",
        sortable: true,
        render: (r) => (
          <span className="capitalize text-text">
            {r.action?.toLowerCase().replace(/_/g, " ") ?? "—"}
          </span>
        ),
      },
      {
        key: "oldValue",
        header: "Old value",
        sortable: false,
        render: (r) => (
          <div className="max-w-xs truncate text-sm font-mono text-muted">
            {r.oldValue ?? "—"}
          </div>
        ),
      },
      {
        key: "details",
        header: "New value / details",
        sortable: false,
        render: (r) => (
          <div className="max-w-md truncate text-sm text-text">
            {r.details ?? "—"}
          </div>
        ),
      },
    ],
    []
  );

  if (!canView) {
    return (
      <div className="space-y-6 p-6">
        <PageHeader title="Audit log" subtitle="Every important action, newest first" />
        <Card className="p-6 text-center">
          <AlertTriangle className="mx-auto h-12 w-12 text-muted mb-3" />
          <h3 className="font-bold text-ink">Restricted access</h3>
          <p className="text-muted">
            Audit logs are available to Admin and Finance roles only.
          </p>
        </Card>
      </div>
    );
  }

  return (
    <div className="space-y-6 p-6">
      <PageHeader
        title="Audit log"
        subtitle="Filter by entity type and ID — newest first"
        actions={
          <Button variant="secondary" icon={X} onClick={handleClear} disabled={!hasSearched}>
            Clear
          </Button>
        }
      />

      {/* Filter form */}
      <Card className="p-4">
        <form onSubmit={handleSearch} className="flex flex-wrap items-end gap-4">
          <div>
            <label className="block text-xs text-muted mb-1">Entity type *</label>
            <select
              value={entityType}
              onChange={(e) => setEntityType(e.target.value)}
              className="w-full h-10 rounded-xl border border-line bg-white px-3 text-sm outline-none focus:border-amber"
              required
            >
              {ENTITY_TYPES.map((t) => (
                <option key={t.value} value={t.value}>
                  {t.label}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs text-muted mb-1">Entity ID *</label>
            <input
              type="number"
              min="1"
              value={entityId}
              onChange={(e) => setEntityId(e.target.value)}
              className="w-full h-10 rounded-xl border border-line bg-white px-3 text-sm outline-none focus:border-amber"
              required
              placeholder="e.g. 42"
            />
          </div>
          <Button type="submit" icon={Search} loading={loading}>
            Search
          </Button>
        </form>
      </Card>

      {/* Results */}
      {hasSearched && (
        <div className="rounded-2xl border border-line bg-white p-2">
          <DataTable
            columns={columns}
            rows={rows}
            loading={loading}
            rowKey="id"
            emptyTitle="No audit entries found"
            emptyText="Try a different entity type or ID"
            minWidth={1000}
          />
        </div>
      )}

      {!hasSearched && (
        <Card className="p-8 text-center">
          <Search className="mx-auto h-12 w-12 text-muted mb-3" />
          <h3 className="font-bold text-ink">Start a search</h3>
          <p className="text-muted">
            Select an entity type and enter its ID to view the audit history.
          </p>
        </Card>
      )}
    </div>
  );
}