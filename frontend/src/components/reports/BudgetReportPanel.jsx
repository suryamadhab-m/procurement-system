import { useMemo, useState } from "react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import Card from "../ui/Card";
import DataTable from "../ui/DataTable";
import EmptyState from "../ui/EmptyState";
import { formatINR, formatShortINR } from "../../lib/format";

const EMPTY_ROWS = [];

function sum(rows, key) {
  return rows.reduce((total, row) => total + Number(row[key] ?? 0), 0);
}

function BudgetTooltip({ active, payload, label }) {
  if (!active || !payload?.length) return null;
  return (
    <div className="rounded-xl bg-ink px-3 py-2 text-sm text-white shadow-lg">
      <div className="mb-1 font-semibold">{label}</div>
      {payload.map((item) => (
        <div key={item.dataKey} className="flex items-center justify-between gap-4">
          <span>{item.name}</span>
          <span className="text-amber">{formatINR(item.value, 0)}</span>
        </div>
      ))}
    </div>
  );
}

export default function BudgetReportPanel({ report, loading }) {
  const [department, setDepartment] = useState("");
  const allRows = report?.rows ?? EMPTY_ROWS;
  const departments = useMemo(
    () => [...new Set(allRows.map((row) => row.departmentCode))].sort(),
    [allRows]
  );
  const rows = useMemo(
    () => department ? allRows.filter((row) => row.departmentCode === department) : allRows,
    [allRows, department]
  );
  const columns = useMemo(() => [
    { key: "departmentCode", header: "Code", sortable: true },
    { key: "departmentName", header: "Department", sortable: true },
    { key: "allocatedAmount", header: "Allocated", align: "right", sortable: true, render: (row) => formatINR(row.allocatedAmount) },
    { key: "committedAmount", header: "Committed", align: "right", sortable: true, render: (row) => formatINR(row.committedAmount) },
    { key: "consumedAmount", header: "Consumed", align: "right", sortable: true, render: (row) => formatINR(row.consumedAmount) },
    { key: "availableAmount", header: "Available", align: "right", sortable: true, render: (row) => formatINR(row.availableAmount) },
    { key: "utilizationPercent", header: "Utilized", align: "right", sortable: true, render: (row) => `${Number(row.utilizationPercent).toFixed(1)}%` },
  ], []);

  if (loading) return <Card><div className="h-72 animate-pulse rounded-xl bg-sand" /></Card>;
  if (!report) return null;

  return (
    <div className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-3">
        <Card>
          <p className="m-0 text-sm font-medium text-muted">Allocated budget</p>
          <p className="mb-0 mt-2 text-2xl font-bold tabular-nums text-ink">{formatINR(sum(rows, "allocatedAmount"), 0)}</p>
        </Card>
        <Card>
          <p className="m-0 text-sm font-medium text-muted">Committed and consumed</p>
          <p className="mb-0 mt-2 text-2xl font-bold tabular-nums text-ink">{formatINR(sum(rows, "utilizedAmount"), 0)}</p>
        </Card>
        <Card>
          <p className="m-0 text-sm font-medium text-muted">Available</p>
          <p className="mb-0 mt-2 text-2xl font-bold tabular-nums text-ink">{formatINR(sum(rows, "availableAmount"), 0)}</p>
        </Card>
      </div>

      <Card>
        <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 className="m-0 font-display text-lg font-bold text-ink">Budget by department</h2>
            <p className="mb-0 mt-1 text-sm text-muted">Fiscal year {report.fiscalYear}</p>
          </div>
          <label className="flex items-center gap-2 text-sm font-medium text-muted">
            Department
            <select
              value={department}
              onChange={(event) => setDepartment(event.target.value)}
              className="h-10 rounded-xl border border-line bg-white px-3 text-sm text-text outline-none focus:border-amber"
            >
              <option value="">All departments</option>
              {departments.map((code) => <option key={code} value={code}>{code}</option>)}
            </select>
          </label>
        </div>
        {rows.length ? (
          <div className="h-80 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={rows} layout="vertical" margin={{ top: 8, right: 20, left: 4, bottom: 8 }}>
                <CartesianGrid stroke="#EFE9DD" horizontal={false} />
                <XAxis type="number" tickFormatter={formatShortINR} tick={{ fill: "#5B6577", fontSize: 11 }} axisLine={false} tickLine={false} />
                <YAxis type="category" dataKey="departmentCode" width={86} tick={{ fill: "#5B6577", fontSize: 12 }} axisLine={false} tickLine={false} />
                <Tooltip content={<BudgetTooltip />} />
                <Legend />
                <Bar dataKey="consumedAmount" name="Consumed" stackId="budget" fill="#0F1A2B" />
                <Bar dataKey="committedAmount" name="Committed" stackId="budget" fill="#E9A23B" />
                <Bar dataKey="availableAmount" name="Available" stackId="budget" fill="#DCEFE3" radius={[0, 6, 6, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <EmptyState title="No budget data" text="No department budgets are available for this fiscal year." />
        )}
      </Card>

      <Card>
        <h2 className="mb-3 mt-0 font-display text-lg font-bold text-ink">Budget details</h2>
        <DataTable
          columns={columns}
          rows={rows}
          rowKey="departmentCode"
          emptyTitle="No budget data"
          emptyText="No department budgets match this filter."
        />
      </Card>
    </div>
  );
}
