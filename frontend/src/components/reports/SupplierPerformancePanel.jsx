import { useMemo, useState } from "react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { Search } from "lucide-react";
import Card from "../ui/Card";
import DataTable from "../ui/DataTable";
import EmptyState from "../ui/EmptyState";
import { formatDateTime } from "../../lib/format";

const EMPTY_ROWS = [];

export default function SupplierPerformancePanel({ report, loading }) {
  const [search, setSearch] = useState("");
  const allRows = report?.rows ?? EMPTY_ROWS;
  const rows = useMemo(() => {
    const query = search.trim().toLowerCase();
    if (!query) return allRows;
    return allRows.filter((row) =>
      [row.supplierCode, row.supplierName].some((value) => value?.toLowerCase().includes(query))
    );
  }, [allRows, search]);
  const chartRows = useMemo(
    () => [...rows]
      .sort((a, b) => Number(b.averageOverallScore) - Number(a.averageOverallScore))
      .slice(0, 10),
    [rows]
  );
  const evaluationCount = rows.reduce((total, row) => total + Number(row.evaluationCount), 0);
  const averageScore = evaluationCount
    ? rows.reduce(
      (total, row) => total + Number(row.averageOverallScore) * Number(row.evaluationCount),
      0
    ) / evaluationCount
    : 0;
  const columns = useMemo(() => [
    { key: "supplierCode", header: "Code", sortable: true, render: (row) => <span className="font-mono font-semibold text-ink">{row.supplierCode}</span> },
    { key: "supplierName", header: "Supplier", sortable: true, render: (row) => <span className="font-medium text-text">{row.supplierName}</span> },
    { key: "evaluationCount", header: "Evaluations", align: "right", sortable: true },
    { key: "averageOnTimeScore", header: "On time", align: "right", sortable: true, render: (row) => `${Number(row.averageOnTimeScore).toFixed(2)} / 5` },
    { key: "averageQualityScore", header: "Quality", align: "right", sortable: true, render: (row) => `${Number(row.averageQualityScore).toFixed(2)} / 5` },
    { key: "averagePriceScore", header: "Price", align: "right", sortable: true, render: (row) => `${Number(row.averagePriceScore).toFixed(2)} / 5` },
    { key: "averageOverallScore", header: "Overall", align: "right", sortable: true, render: (row) => <span className="font-semibold tabular-nums">{Number(row.averageOverallScore).toFixed(2)} / 5</span> },
    { key: "latestEvaluationAt", header: "Last evaluated", sortable: true, render: (row) => <span className="whitespace-nowrap text-muted">{formatDateTime(row.latestEvaluationAt)}</span> },
  ], []);

  if (loading) return <Card><div className="h-72 animate-pulse rounded-xl bg-sand" /></Card>;
  if (!report) return null;

  return (
    <div className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-2">
        <Card>
          <p className="m-0 text-sm font-medium text-muted">Suppliers evaluated</p>
          <p className="mb-0 mt-2 text-2xl font-bold tabular-nums text-ink">{rows.length.toLocaleString("en-IN")}</p>
        </Card>
        <Card>
          <p className="m-0 text-sm font-medium text-muted">Average overall score</p>
          <p className="mb-0 mt-2 text-2xl font-bold tabular-nums text-ink">
            {rows.length ? averageScore.toFixed(2) : "—"}
            {rows.length > 0 && <span className="text-base font-medium text-muted"> / 5</span>}
          </p>
          <p className="mb-0 mt-1 text-xs text-muted">{evaluationCount.toLocaleString("en-IN")} submitted evaluations</p>
        </Card>
      </div>

      <Card>
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="m-0 font-display text-lg font-bold text-ink">Supplier scorecards</h2>
            <p className="mb-0 mt-1 text-sm text-muted">Top ten by average overall score</p>
          </div>
          <label className="relative">
            <Search size={16} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted" aria-hidden="true" />
            <input
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Filter suppliers"
              aria-label="Filter suppliers by code or name"
              className="h-10 w-64 rounded-xl border border-line bg-white pl-9 pr-3 text-sm outline-none focus:border-amber"
            />
          </label>
        </div>
        {chartRows.length ? (
          <div className="h-80 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={chartRows} layout="vertical" margin={{ top: 8, right: 20, left: 8, bottom: 8 }}>
                <CartesianGrid stroke="#EFE9DD" horizontal={false} />
                <XAxis type="number" domain={[0, 5]} tick={{ fill: "#5B6577", fontSize: 11 }} axisLine={false} tickLine={false} />
                <YAxis type="category" dataKey="supplierName" width={150} tick={{ fill: "#5B6577", fontSize: 11 }} axisLine={false} tickLine={false} />
                <Tooltip formatter={(value) => [`${Number(value).toFixed(2)} / 5`, "Overall score"]} />
                <Bar dataKey="averageOverallScore" name="Overall score" fill="#E9A23B" radius={[0, 7, 7, 0]} maxBarSize={24} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <EmptyState title={search ? "No matching suppliers" : "No supplier evaluations yet"} text={search ? "Try another supplier name or code." : "Submitted supplier evaluations will appear here."} />
        )}
      </Card>

      <Card>
        <h2 className="mb-3 mt-0 font-display text-lg font-bold text-ink">Supplier details</h2>
        <DataTable
          columns={columns}
          rows={rows}
          rowKey="supplierCode"
          emptyTitle={search ? "No matching suppliers" : "No supplier evaluations yet"}
          emptyText={search ? "Try another supplier name or code." : "Supplier scorecards will appear when evaluations are submitted."}
        />
      </Card>
    </div>
  );
}
