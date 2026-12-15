import { useMemo } from "react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import Card from "../ui/Card";
import ChartTooltip from "../ui/ChartTooltip";
import DataTable from "../ui/DataTable";
import EmptyState from "../ui/EmptyState";
import { formatINR, formatShortINR } from "../../lib/format";

export default function SpendReportPanel({ report, loading }) {
  const columns = useMemo(() => [
    { key: "key", header: "Group", sortable: true, render: (row) => <span className="font-semibold text-ink">{row.key}</span> },
    { key: "poCount", header: "Purchase orders", align: "right", sortable: true },
    {
      key: "totalSpend",
      header: "Total spend",
      align: "right",
      sortable: true,
      render: (row) => <span className="whitespace-nowrap font-semibold tabular-nums">{formatINR(row.totalSpend)}</span>,
    },
    {
      key: "budgetAllocated",
      header: "Budget allocated",
      align: "right",
      sortable: true,
      render: (row) => row.budgetAllocated == null ? "—" : formatINR(row.budgetAllocated),
    },
    {
      key: "budgetUsedPercent",
      header: "Budget used",
      align: "right",
      sortable: true,
      render: (row) => row.budgetUsedPercent == null ? "—" : `${Number(row.budgetUsedPercent).toFixed(1)}%`,
    },
  ], []);

  const chartRows = useMemo(() => report?.rows ?? [], [report]);

  if (loading) return <Card><div className="h-72 animate-pulse rounded-xl bg-sand" /></Card>;
  if (!report) return null;

  return (
    <div className="space-y-5">
      <div className="grid gap-4 sm:grid-cols-2">
        <Card>
          <p className="m-0 text-sm font-medium text-muted">Total spend</p>
          <p className="mb-0 mt-2 text-2xl font-bold tabular-nums text-ink">{formatINR(report.totalSpend, 0)}</p>
          <p className="mb-0 mt-1 text-xs text-muted">{report.from} to {report.to}</p>
        </Card>
        <Card>
          <p className="m-0 text-sm font-medium text-muted">Purchase orders in range</p>
          <p className="mb-0 mt-2 text-2xl font-bold tabular-nums text-ink">
            {chartRows.reduce((total, row) => total + Number(row.poCount), 0).toLocaleString("en-IN")}
          </p>
          <p className="mb-0 mt-1 text-xs text-muted">Grouped by {report.groupBy}</p>
        </Card>
      </div>

      <Card>
        <h2 className="mb-4 mt-0 font-display text-lg font-bold text-ink">Spend by {report.groupBy}</h2>
        {chartRows.length ? (
          <div className="h-80 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={chartRows} margin={{ top: 8, right: 12, left: 8, bottom: 8 }}>
                <CartesianGrid stroke="#EFE9DD" vertical={false} />
                <XAxis dataKey="key" tick={{ fill: "#5B6577", fontSize: 12 }} axisLine={false} tickLine={false} />
                <YAxis tickFormatter={formatShortINR} tick={{ fill: "#5B6577", fontSize: 11 }} axisLine={false} tickLine={false} width={66} />
                <Tooltip content={<ChartTooltip total={report.totalSpend} />} cursor={{ fill: "#F5F2EC" }} />
                <Bar dataKey="totalSpend" name="Spend" fill="#E9A23B" radius={[7, 7, 0, 0]} maxBarSize={56} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <EmptyState title="No spend found" text="Try a different date range or grouping." />
        )}
      </Card>

      <Card>
        <h2 className="mb-3 mt-0 font-display text-lg font-bold text-ink">Spend details</h2>
        <DataTable
          columns={columns}
          rows={chartRows}
          rowKey="key"
          loading={false}
          emptyTitle="No spend found"
          emptyText="There are no purchase orders matching these filters."
        />
      </Card>
    </div>
  );
}
