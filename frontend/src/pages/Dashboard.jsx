
import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  AlertCircle,
  ArrowUpRight,
  BellRing,
  BriefcaseBusiness,
  CalendarClock,
  ChartNoAxesCombined,
  ClipboardList,
  FileText,
  RefreshCw,
  Send,
  Wallet,
} from "lucide-react";
import {
  Bar,
  BarChart,
  Cell,
  Pie,
  PieChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";

import api, { errorMessage, unwrap } from "../api/client";
import { useCurrentUser } from "../components/layout/userContext";
import Card from "../components/ui/Card";
import ChartTooltip from "../components/ui/ChartTooltip";
import CountUp from "../components/ui/CountUp";
import DataTable from "../components/ui/DataTable";
import EmptyState from "../components/ui/EmptyState";
import PageHeader from "../components/ui/PageHeader";
import Skeleton from "../components/ui/Skeleton";
import StatusBadge from "../components/ui/StatusBadge";
import Button from "../components/ui/Button";
import { useToast } from "../components/ui/toastContext";

import LiveOrders from "../components/dashboard/LiveOrders";

import { formatDate, formatINR, formatShortINR } from "../lib/format";
import { hasAnyRole } from "../lib/roles";
import { statusInfo } from "../lib/status";

const REMINDER_ROLES = ["PROCUREMENT_OFFICER", "ADMIN"];
const DETAIL_ROLES = ["PROCUREMENT_OFFICER", "FINANCE", "ADMIN"];

const PO_STATUS_COLORS = {
  CREATED: "#64748B",
  SENT: "#3B82F6",
  CONFIRMED: "#8B5CF6",
  PARTIALLY_DELIVERED: "#E9A23B",
  DELIVERED: "#2F7D4F",
  CLOSED: "#1F2937",
  CANCELLED: "#9A2A16",
};

function isEmployeeOnly(user) {
  return hasAnyRole(user, ["EMPLOYEE"])
    && !hasAnyRole(user, ["MANAGER", "PROCUREMENT_OFFICER", "FINANCE", "ADMIN"]);
}

function greetingForHour(hour) {
  // Midnight to 4:59 am still counts as evening, not morning.
  if (hour < 5) return "Good evening";
  if (hour < 12) return "Good morning";
  if (hour < 17) return "Good afternoon";
  return "Good evening";
}

function firstName(fullName) {
  return fullName?.trim().split(/\s+/)[0] || "there";
}

function monthLabel(key) {
  const [year, month] = key.split("-").map(Number);

  if (!year || !month) return key;

  return new Date(year, month - 1, 1).toLocaleDateString("en-IN", {
    month: "short",
    year: "2-digit",
  });
}

function StatCard({
  title,
  value,
  icon: Icon,
  hint,
  money = false,
  suffix = "",
}) {
  return (
    <Card className="min-w-0">
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="m-0 text-sm font-medium text-muted">
            {title}
          </p>

          <p className="mt-2 text-2xl font-bold tabular-nums text-ink">
            <CountUp value={value} money={money} suffix={suffix} />
          </p>

          {hint && (
            <p className="mt-1 text-xs text-muted">
              {hint}
            </p>
          )}
        </div>

        <span
          className="rounded-xl bg-sand p-2.5 text-ink"
          aria-hidden="true"
        >
          <Icon size={20} />
        </span>
      </div>
    </Card>
  );
}

function PurchaseOrderTooltip({ active, payload }) {
  if (!active || !payload?.length) return null;

  const row = payload[0].payload;

  return (
    <div className="rounded-xl bg-ink px-3 py-2 text-sm text-white shadow-lg">
      <div className="font-semibold">{row.label}</div>
      <div className="text-amber">
        {row.value} purchase orders
      </div>
    </div>
  );
}

function InlineError({ message, onRetry }) {
  return (
    <div
      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E9C9C1] bg-[#FBEFEC] px-4 py-3 text-sm text-danger"
      role="alert"
    >
      <span className="inline-flex items-center gap-2">
        <AlertCircle size={17} />
        {message}
      </span>

      {onRetry && (
        <Button
          variant="secondary"
          icon={RefreshCw}
          onClick={onRetry}
        >
          Try again
        </Button>
      )}
    </div>
  );
}

export default function Dashboard() {
  const me = useCurrentUser();
  const navigate = useNavigate();
  const toast = useToast();

  const employeeOnly = isEmployeeOnly(me);
  const canOpenOrders = hasAnyRole(me, DETAIL_ROLES);
  const canSendReminders = hasAnyRole(me, REMINDER_ROLES);

  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadKey, setReloadKey] = useState(0);

  const [chartMode, setChartMode] = useState("department");
  const [monthlyReport, setMonthlyReport] = useState(null);
  const [monthlyLoading, setMonthlyLoading] = useState(false);
  const [monthlyError, setMonthlyError] = useState("");
  const [monthlyReloadKey, setMonthlyReloadKey] = useState(0);

  const [remindingId, setRemindingId] = useState(null);

  // Dashboard summary
  useEffect(() => {
    if (!me) return undefined;

    let active = true;

    api.get("/dashboard/summary")
      .then((res) => {
        if (active) setSummary(unwrap(res));
      })
      .catch((err) => {
        if (active) setError(errorMessage(err));
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [me, reloadKey]);

  // Monthly spend report
  useEffect(() => {
    if (!summary || chartMode !== "month" || employeeOnly) {
      return undefined;
    }

    const startYear = Number(summary.fiscalYear?.slice(0, 4));

    if (!Number.isInteger(startYear) || startYear < 1900) {
      return undefined;
    }

    let active = true;

    api.get("/reports/spend", {
      params: {
        groupBy: "month",
        from: `${startYear}-04-01`,
        to: `${startYear + 1}-03-31`,
      },
    })
      .then((res) => {
        if (active) setMonthlyReport(unwrap(res));
      })
      .catch((err) => {
        if (active) setMonthlyError(errorMessage(err));
      })
      .finally(() => {
        if (active) setMonthlyLoading(false);
      });

    return () => {
      active = false;
    };
  }, [summary, chartMode, employeeOnly, monthlyReloadKey]);

  const requisitionCount = useMemo(
    () =>
      Object.values(summary?.requisitionsByStatus ?? {})
        .reduce((total, count) => total + Number(count), 0),
    [summary]
  );

  const spendRows = useMemo(() => {
    if (chartMode === "month") {
      return (monthlyReport?.rows ?? []).map((row) => ({
        ...row,
        label: monthLabel(row.key),
      }));
    }

    return (summary?.spendByDepartment ?? []).map((row) => ({
      ...row,
      label: row.key,
    }));
  }, [chartMode, monthlyReport, summary]);

  const poStatusRows = useMemo(
    () =>
      Object.entries(summary?.purchaseOrdersByStatus ?? {})
        .map(([status, value]) => ({
          status,
          label: statusInfo(status).label,
          value: Number(value),
        }))
        .filter((row) => row.value > 0),
    [summary]
  );

  const remindSupplier = useCallback(async (order) => {
    setRemindingId(order.id);

    try {
      await api.post(`/purchase-orders/${order.id}/reminder`);
      toast(`Reminder sent for ${order.poNumber}`, "success");
    } catch (err) {
      toast(errorMessage(err), "error");
    } finally {
      setRemindingId(null);
    }
  }, [toast]);

  const changeChartMode = (mode) => {
    if (mode === "month") {
      setMonthlyError("");
      setMonthlyLoading(true);
    } else {
      setMonthlyLoading(false);
    }

    setChartMode(mode);
  };

  // Recent purchase order table columns
  const columns = useMemo(() => {
    const base = [
      {
        key: "poNumber",
        header: "PO #",
        sortable: true,
        render: (row) => (
          <span className="font-mono font-semibold text-ink">
            {row.poNumber}
          </span>
        ),
      },
      {
        key: "supplierName",
        header: "Supplier",
        sortable: true,
        render: (row) => (
          <span className="font-medium text-text">
            {row.supplierName}
          </span>
        ),
      },
      {
        key: "status",
        header: "Status",
        sortable: true,
        render: (row) => <StatusBadge status={row.status} />,
      },
      {
        key: "grandTotal",
        header: "Total",
        align: "right",
        sortable: true,
        render: (row) => (
          <span className="whitespace-nowrap font-semibold tabular-nums">
            {formatINR(row.grandTotal, 0)}
          </span>
        ),
      },
      {
        key: "expectedDeliveryDate",
        header: "Expected delivery",
        align: "right",
        sortable: true,
        render: (row) => (
          <span className="whitespace-nowrap text-muted">
            {formatDate(row.expectedDeliveryDate)}
          </span>
        ),
      },
    ];

    if (canSendReminders) {
      base.push({
        key: "reminder",
        header: "Action",
        align: "right",
        render: (row) => (
          <Button
            variant="secondary"
            icon={Send}
            className="h-9 px-3"
            loading={remindingId === row.id}
            disabled={remindingId !== null && remindingId !== row.id}
            aria-label={`Send reminder for ${row.poNumber}`}
            onClick={(event) => {
              event.stopPropagation();
              remindSupplier(row);
            }}
          >
            Remind
          </Button>
        ),
      });
    }

    return base;
  }, [canSendReminders, remindingId, remindSupplier]);

  // Loading state
  if (loading) {
    return (
      <div className="space-y-6 p-6">
        <Skeleton rows={7} />
      </div>
    );
  }

  // Error state
  if (error) {
    return (
      <div className="space-y-6 p-6">
        <PageHeader
          title="Dashboard"
          subtitle="Your procurement overview"
        />

        <InlineError
          message={error}
          onRetry={() => {
            setLoading(true);
            setError("");
            setReloadKey((key) => key + 1);
          }}
        />
      </div>
    );
  }

  if (!summary) return null;

  const greeting = greetingForHour(new Date().getHours());

  const chartLoading = chartMode === "month" && monthlyLoading;
  const chartError = chartMode === "month" ? monthlyError : "";

  const fiscalYearInvalid =
    chartMode === "month" &&
    (
      !Number.isInteger(Number(summary.fiscalYear?.slice(0, 4))) ||
      Number(summary.fiscalYear?.slice(0, 4)) < 1900
    );

  const visibleChartError = fiscalYearInvalid
    ? "The fiscal year returned by the server is invalid."
    : chartError;

  const chartTotal =
    chartMode === "month"
      ? monthlyReport?.totalSpend
      : summary.spendThisYear;

  const chartHasRows = spendRows.length > 0;
  const recentOrders = summary.recentPurchaseOrders ?? [];
  const firstNameLabel = firstName(me?.fullName);

  return (
    <div className="space-y-6 p-6">

      <PageHeader
        title="Dashboard"
        subtitle={`Procurement overview for FY ${summary.fiscalYear}`}
      />

      {/* Welcome section */}
      <section
        className="rounded-3xl bg-ink px-6 py-7 text-white md:px-8"
        aria-labelledby="welcome-title"
      >
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <p className="mb-2 text-sm font-semibold uppercase tracking-[0.12em] text-amber">
              Procurement at a glance
            </p>

            <h2
              id="welcome-title"
              className="m-0 font-display text-3xl font-bold"
            >
              {greeting}, {firstNameLabel}
            </h2>

            <p className="mb-0 mt-2 max-w-2xl text-sm text-white/75">
              {employeeOnly
                ? "Here is an overview of your requisitions and pending approvals."
                : `Track purchase activity${me?.department ? ` for ${me.department}` : ""}, spending and upcoming deliveries.`}
            </p>
          </div>

          {!employeeOnly && (
            <div className="inline-flex items-center gap-2 rounded-xl border border-white/15 bg-white/10 px-4 py-2 text-sm text-white/85">
              <CalendarClock size={17} aria-hidden="true" />
              Fiscal year {summary.fiscalYear}
            </div>
          )}
        </div>
      </section>

      {/* Key metrics */}
      <section
        className={`grid grid-cols-1 gap-4 sm:grid-cols-2 ${
          employeeOnly ? "xl:grid-cols-2" : "lg:grid-cols-3 xl:grid-cols-6"
        }`}
        aria-label="Key metrics"
      >
        <StatCard
          title="Requisitions"
          value={requisitionCount}
          icon={FileText}
          hint="Visible to your role"
        />

        <StatCard
          title="My pending approvals"
          value={summary.myPendingApprovals}
          icon={ClipboardList}
          hint={`${summary.dueSoon} due within 24 hours`}
        />

        {!employeeOnly && (
          <>
            <StatCard
              title="Purchase orders"
              value={Object.values(summary.purchaseOrdersByStatus ?? {})
                .reduce((total, count) => total + Number(count), 0)}
              icon={BriefcaseBusiness}
              hint="Current order pipeline"
            />

            <StatCard
              title="Spend this year"
              value={summary.spendThisYear}
              icon={ChartNoAxesCombined}
              money
            />

            <StatCard
              title="Budget used"
              value={summary.budgetUsedPercent}
              icon={Wallet}
              suffix="%"
              hint="Committed and consumed"
            />

            <StatCard
              title="Budget available"
              value={summary.budgetAvailable}
              icon={Wallet}
              money
            />
          </>
        )}
      </section>

      {/* Next delivery due */}
      {!employeeOnly && summary.nextDeliveryDue && (
        <Card className="border-l-4 border-l-amber">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex items-start gap-3">
              <span
                className="rounded-xl bg-[#FBF3E4] p-2.5 text-amber-dark"
                aria-hidden="true"
              >
                <BellRing size={20} />
              </span>

              <div>
                <p className="m-0 text-xs font-semibold uppercase tracking-wide text-muted">
                  Next delivery due
                </p>

                <p className="mb-0 mt-1 font-semibold text-ink">
                  {summary.nextDeliveryDue.poNumber} ·{" "}
                  {summary.nextDeliveryDue.supplierName}
                </p>

                <p className="mb-0 mt-1 text-sm text-muted">
                  Expected{" "}
                  {formatDate(summary.nextDeliveryDue.expectedDeliveryDate)}
                </p>
              </div>
            </div>

            {canOpenOrders && (
              <Button
                variant="secondary"
                icon={ArrowUpRight}
                onClick={() =>
                  navigate(`/purchase-orders/${summary.nextDeliveryDue.id}`)
                }
              >
                View purchase order
              </Button>
            )}
          </div>
        </Card>
      )}

      {/* Phase 50: Live Orders Dashboard */}
      {canOpenOrders && <LiveOrders />}

      {/* Spend trend and purchase order charts */}
      <section
        className={`grid grid-cols-1 gap-6 ${
          employeeOnly ? "" : "xl:grid-cols-[1.4fr_1fr]"
        }`}
      >
        <Card className="min-w-0">
          <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
            <div>
              <h2 className="m-0 font-display text-lg font-bold text-ink">
                Spend trend
              </h2>

              <p className="mb-0 mt-1 text-sm text-muted">
                {employeeOnly
                  ? "Spend reporting is not available for Employee accounts."
                  : "Purchase order spend in the current fiscal year"}
              </p>
            </div>

            {!employeeOnly && (
              <div
                className="flex rounded-xl border border-line bg-sand p-1"
                role="group"
                aria-label="Spend chart grouping"
              >
                {[
                  ["department", "Department"],
                  ["month", "Month"],
                ].map(([value, label]) => (
                  <button
                    key={value}
                    type="button"
                    aria-pressed={chartMode === value}
                    onClick={() => changeChartMode(value)}
                    className={`rounded-lg px-3 py-2 text-xs font-semibold transition ${
                      chartMode === value
                        ? "bg-white text-ink shadow-sm"
                        : "text-muted hover:text-ink"
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            )}
          </div>

          {employeeOnly ? (
            <EmptyState
              title="Spend data is not available"
              text="Your dashboard shows your own requisition and approval activity."
            />
          ) : visibleChartError ? (
            <InlineError
              message={visibleChartError}
              onRetry={
                fiscalYearInvalid
                  ? undefined
                  : () => {
                      setMonthlyLoading(true);
                      setMonthlyError("");
                      setMonthlyReloadKey((key) => key + 1);
                    }
              }
            />
          ) : chartLoading ? (
            <Skeleton rows={4} />
          ) : chartHasRows ? (
            <div
              className="h-72 w-full"
              aria-label={`${chartMode} spend chart`}
            >
              <ResponsiveContainer width="100%" height="100%">
                <BarChart
                  data={spendRows}
                  margin={{
                    top: 8,
                    right: 12,
                    left: 8,
                    bottom: 8,
                  }}
                >
                  <CartesianGrid
                    stroke="#EFE9DD"
                    vertical={false}
                  />

                  <XAxis
                    dataKey="label"
                    tick={{ fill: "#5B6577", fontSize: 12 }}
                    axisLine={false}
                    tickLine={false}
                  />

                  <YAxis
                    tickFormatter={formatShortINR}
                    tick={{ fill: "#5B6577", fontSize: 11 }}
                    axisLine={false}
                    tickLine={false}
                    width={66}
                  />

                  <Tooltip
                    content={<ChartTooltip total={chartTotal} />}
                    cursor={{ fill: "#F5F2EC" }}
                  />

                  <Bar
                    dataKey="totalSpend"
                    name="Spend"
                    fill="#E9A23B"
                    radius={[7, 7, 0, 0]}
                    maxBarSize={54}
                  />
                </BarChart>
              </ResponsiveContainer>
            </div>
          ) : (
            <EmptyState
              title="No spend recorded"
              text="There are no purchase orders in this fiscal year yet."
            />
          )}
        </Card>

        {!employeeOnly && (
          <Card className="min-w-0">
            <div className="mb-2">
              <h2 className="m-0 font-display text-lg font-bold text-ink">
                Purchase orders by status
              </h2>

              <p className="mb-0 mt-1 text-sm text-muted">
                Current order pipeline
              </p>
            </div>

            {poStatusRows.length ? (
              <div className="grid grid-cols-1 items-center gap-4 sm:grid-cols-[1fr_1fr] xl:grid-cols-1 2xl:grid-cols-[1fr_1fr]">
                <div className="h-56 min-w-0">
                  <ResponsiveContainer width="100%" height="100%">
                    <PieChart>
                      <Pie
                        data={poStatusRows}
                        dataKey="value"
                        nameKey="label"
                        innerRadius="58%"
                        outerRadius="82%"
                        paddingAngle={3}
                      >
                        {poStatusRows.map((row) => (
                          <Cell
                            key={row.status}
                            fill={PO_STATUS_COLORS[row.status] ?? "#8A5410"}
                          />
                        ))}
                      </Pie>

                      <Tooltip content={<PurchaseOrderTooltip />} />
                    </PieChart>
                  </ResponsiveContainer>
                </div>

                <div className="space-y-2">
                  {poStatusRows.map((row) => (
                    <div
                      key={row.status}
                      className="flex items-center justify-between gap-3 text-sm"
                    >
                      <span className="inline-flex min-w-0 items-center gap-2 text-muted">
                        <span
                          className="h-2.5 w-2.5 shrink-0 rounded-full"
                          style={{
                            backgroundColor:
                              PO_STATUS_COLORS[row.status] ?? "#8A5410",
                          }}
                        />

                        <span className="truncate">{row.label}</span>
                      </span>

                      <span className="font-semibold tabular-nums text-ink">
                        {row.value}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            ) : (
              <EmptyState
                title="No purchase orders yet"
                text="Order status totals will appear here when purchase orders are created."
              />
            )}
          </Card>
        )}
      </section>

      {/* Employee requisition status / Recent purchase orders */}
      {employeeOnly ? (
        <Card>
          <h2 className="mb-2 mt-0 font-display text-lg font-bold text-ink">
            Your requisitions by status
          </h2>

          <div className="flex flex-wrap gap-2">
            {Object.entries(summary.requisitionsByStatus ?? {})
              .filter(([, count]) => Number(count) > 0)
              .map(([status, count]) => (
                <span
                  key={status}
                  className="inline-flex items-center gap-2 rounded-full bg-sand px-3 py-1.5 text-sm"
                >
                  <StatusBadge status={status} />

                  <span className="font-semibold tabular-nums text-ink">
                    {count}
                  </span>
                </span>
              ))}

            {!Object.values(summary.requisitionsByStatus ?? {})
              .some((count) => Number(count) > 0) && (
              <p className="mb-0 text-sm text-muted">
                You have no requisitions yet.
              </p>
            )}
          </div>
        </Card>
      ) : (
        <Card>
          <div className="mb-3 flex flex-wrap items-start justify-between gap-3">
            <div>
              <h2 className="m-0 font-display text-lg font-bold text-ink">
                Recent purchase orders
              </h2>

              <p className="mb-0 mt-1 text-sm text-muted">
                Latest five orders visible to your role
              </p>
            </div>

            {canOpenOrders && (
              <Button
                variant="secondary"
                icon={ArrowUpRight}
                onClick={() => navigate("/purchase-orders")}
              >
                All purchase orders
              </Button>
            )}
          </div>

          <DataTable
            columns={columns}
            rows={recentOrders}
            rowKey="id"
            onRowClick={
              canOpenOrders
                ? (row) => navigate(`/purchase-orders/${row.id}`)
                : undefined
            }
            emptyTitle="No purchase orders yet"
            emptyText="Recent orders will appear here once they are created."
          />
        </Card>
      )}
    </div>
  );
}
