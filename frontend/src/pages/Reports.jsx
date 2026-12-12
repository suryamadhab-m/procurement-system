import { useEffect, useState } from "react";
import { AlertCircle, ChartNoAxesCombined, Factory, RefreshCw, Wallet } from "lucide-react";
import api, { errorMessage, unwrap } from "../api/client";
import BudgetReportPanel from "../components/reports/BudgetReportPanel";
import ReportExportButtons from "../components/reports/ReportExportButtons";
import SpendReportPanel from "../components/reports/SpendReportPanel";
import SupplierPerformancePanel from "../components/reports/SupplierPerformancePanel";
import Button from "../components/ui/Button";
import Card from "../components/ui/Card";
import PageHeader from "../components/ui/PageHeader";
import { useCurrentUser } from "../components/layout/userContext";

const TABS = [
  { id: "spend", label: "Spend", icon: ChartNoAxesCombined },
  { id: "budget", label: "Budget", icon: Wallet },
  { id: "suppliers", label: "Suppliers", icon: Factory },
];

const GROUP_BY_OPTIONS = [
  ["department", "Department"],
  ["month", "Month"],
  ["category", "Category"],
  ["supplier", "Supplier"],
];

function currentFiscalYearRange() {
  const today = new Date();
  const startYear = today.getMonth() >= 3 ? today.getFullYear() : today.getFullYear() - 1;
  return {
    from: `${startYear}-04-01`,
    to: `${startYear + 1}-03-31`,
  };
}

function ReportError({ message, onRetry }) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E9C9C1] bg-[#FBEFEC] px-4 py-3 text-sm text-danger" role="alert">
      <span className="inline-flex items-center gap-2"><AlertCircle size={17} />{message}</span>
      <Button variant="secondary" icon={RefreshCw} onClick={onRetry}>Try again</Button>
    </div>
  );
}

export default function Reports() {
  const me = useCurrentUser();
  const [activeTab, setActiveTab] = useState("spend");
  const [spendFilters, setSpendFilters] = useState({ groupBy: "department", ...currentFiscalYearRange() });
  const [appliedSpendFilters, setAppliedSpendFilters] = useState(spendFilters);
  const [filterError, setFilterError] = useState("");
  const [spendReport, setSpendReport] = useState(null);
  const [budgetReport, setBudgetReport] = useState(null);
  const [supplierReport, setSupplierReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [reportError, setReportError] = useState("");
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!me) return undefined;
    let active = true;
    const request = activeTab === "spend"
      ? api.get("/reports/spend", { params: appliedSpendFilters })
      : activeTab === "budget"
        ? api.get("/reports/budget-utilization")
        : api.get("/reports/supplier-performance");

    request
      .then((res) => {
        if (!active) return;
        const data = unwrap(res);
        if (activeTab === "spend") setSpendReport(data);
        if (activeTab === "budget") setBudgetReport(data);
        if (activeTab === "suppliers") setSupplierReport(data);
      })
      .catch((err) => {
        if (active) setReportError(errorMessage(err));
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [activeTab, appliedSpendFilters, me, reloadKey]);

  const applySpendFilters = (event) => {
    event.preventDefault();
    if (!spendFilters.from || !spendFilters.to) {
      setFilterError("Choose both a start date and an end date.");
      return;
    }
    if (spendFilters.from > spendFilters.to) {
      setFilterError("The start date must be on or before the end date.");
      return;
    }
    setFilterError("");
    setLoading(true);
    setReportError("");
    setAppliedSpendFilters({ ...spendFilters });
  };

  const exportType = activeTab === "spend"
    ? "spend"
    : activeTab === "budget"
      ? "budget-utilization"
      : "supplier-performance";
  const exportParams = activeTab === "spend" ? appliedSpendFilters : {};
  const currentReport = activeTab === "spend"
    ? spendReport
    : activeTab === "budget"
      ? budgetReport
      : supplierReport;

  return (
    <div className="space-y-6 p-6">
      <PageHeader
        title="Reports"
        subtitle="Explore procurement spend, budget utilization and supplier performance"
        actions={<ReportExportButtons type={exportType} params={exportParams} disabled={loading || !currentReport || Boolean(reportError)} />}
      />

      <div className="flex flex-wrap gap-2" role="tablist" aria-label="Report categories">
        {TABS.map(({ id, label, icon: Icon }) => (
          <button
            key={id}
            id={`report-tab-${id}`}
            type="button"
            role="tab"
            aria-selected={activeTab === id}
            aria-controls={`report-panel-${id}`}
            onClick={() => {
              setLoading(true);
              setReportError("");
              setActiveTab(id);
            }}
            className={`inline-flex h-11 items-center gap-2 rounded-xl border px-4 text-sm font-semibold transition ${
              activeTab === id
                ? "border-ink bg-ink text-white"
                : "border-line bg-white text-muted hover:bg-sand hover:text-ink"
            }`}
          >
            <Icon size={17} aria-hidden="true" />
            {label}
          </button>
        ))}
      </div>

      {activeTab === "spend" && (
        <Card>
          <form onSubmit={applySpendFilters} className="flex flex-wrap items-end gap-3">
            <label className="flex min-w-40 flex-col gap-1.5 text-xs font-semibold text-muted">
              Group by
              <select
                value={spendFilters.groupBy}
                onChange={(event) => setSpendFilters((filters) => ({ ...filters, groupBy: event.target.value }))}
                className="h-11 rounded-xl border border-line bg-white px-3 text-sm font-normal text-text outline-none focus:border-amber"
              >
                {GROUP_BY_OPTIONS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </label>
            <label className="flex min-w-40 flex-col gap-1.5 text-xs font-semibold text-muted">
              From
              <input
                type="date"
                value={spendFilters.from}
                onChange={(event) => setSpendFilters((filters) => ({ ...filters, from: event.target.value }))}
                className="h-11 rounded-xl border border-line bg-white px-3 text-sm font-normal text-text outline-none focus:border-amber"
              />
            </label>
            <label className="flex min-w-40 flex-col gap-1.5 text-xs font-semibold text-muted">
              To
              <input
                type="date"
                value={spendFilters.to}
                onChange={(event) => setSpendFilters((filters) => ({ ...filters, to: event.target.value }))}
                className="h-11 rounded-xl border border-line bg-white px-3 text-sm font-normal text-text outline-none focus:border-amber"
              />
            </label>
            <Button type="submit" loading={loading}>Apply filters</Button>
          </form>
          {filterError && <p className="mb-0 mt-3 text-sm text-danger" role="alert">{filterError}</p>}
        </Card>
      )}

      {activeTab === "budget" && (
        <p className="m-0 text-sm text-muted">
          Budget data is scoped to the departments available to your role. Downloads include all data available to your role.
        </p>
      )}
      {activeTab === "suppliers" && (
        <p className="m-0 text-sm text-muted">
          Supplier evaluations are aggregated across submitted scorecards. Downloads include all data available to your role.
        </p>
      )}

      {reportError ? (
        <ReportError
          message={reportError}
          onRetry={() => {
            setLoading(true);
            setReportError("");
            setReloadKey((key) => key + 1);
          }}
        />
      ) : (
        <div id={`report-panel-${activeTab}`} role="tabpanel" aria-labelledby={`report-tab-${activeTab}`}>
          {activeTab === "spend" && <SpendReportPanel report={spendReport} loading={loading} />}
          {activeTab === "budget" && <BudgetReportPanel report={budgetReport} loading={loading} />}
          {activeTab === "suppliers" && <SupplierPerformancePanel report={supplierReport} loading={loading} />}
        </div>
      )}
    </div>
  );
}