
import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { AlertCircle, Clock3, RefreshCw, Radio } from "lucide-react";

import api, { errorMessage, unwrap } from "../../api/client";
import Card from "../ui/Card";
import EmptyState from "../ui/EmptyState";
import Button from "../ui/Button";
import { formatDate } from "../../lib/format";
import Skeleton from "../ui/Skeleton";

const POLL_INTERVAL = 5000;   // refresh every 5 s so supplier updates show almost at once
const HIGHLIGHT_DURATION = 2000;

const STATUS_STEPS = [
  { key: "SENT", label: "Sent" },
  { key: "CONFIRMED", label: "Accepted" },
  { key: "PROCESSING", label: "Processing" },
  { key: "DISPATCHED", label: "Dispatched" },
  { key: "DELIVERED", label: "Delivered" },
];

const OPEN_STATUSES = [
  "SENT",
  "CONFIRMED",
  "PROCESSING",
  "DISPATCHED",
  "PARTIALLY_DELIVERED",
];

const STATUS_STYLES = {
  SENT: "bg-blue-50 text-blue-700 border-blue-200",
  CONFIRMED: "bg-violet-50 text-violet-700 border-violet-200",
  PROCESSING: "bg-amber-50 text-amber-700 border-amber-200",
  DISPATCHED: "bg-indigo-50 text-indigo-700 border-indigo-200",
  PARTIALLY_DELIVERED: "bg-orange-50 text-orange-700 border-orange-200",
  DELIVERED: "bg-green-50 text-green-700 border-green-200",
};

function formatStatus(status) {
  return status
    ?.toLowerCase()
    .split("_")
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
    .join(" ") ?? "Unknown";
}

function formatQuantity(value) {
  return Number(value ?? 0).toLocaleString("en-IN", {
    maximumFractionDigits: 2,
  });
}

function getStepIndex(status) {
  if (status === "PARTIALLY_DELIVERED") return 4;

  return STATUS_STEPS.findIndex((step) => step.key === status);
}

// Order progress follows the steps: Sent 0% → Accepted 25% → Processing 50% → Dispatched 75% → Delivered 100%.
// While goods arrive in parts, the last 25% fills with the share delivered (5 of 10 → 87.5%).
const STEP_PERCENT = { SENT: 0, CONFIRMED: 25, PROCESSING: 50, DISPATCHED: 75, DELIVERED: 100, CLOSED: 100 };

function getProgress(order) {
  if (order.status === "PARTIALLY_DELIVERED") {
    const delivered = Math.min(100, Math.max(0, Number(order.progressPercent ?? 0)));
    return 75 + (delivered * 25) / 100;
  }
  return STEP_PERCENT[order.status] ?? 0;
}

function StatusChip({ status, count }) {
  return (
    <div className="inline-flex items-center gap-2 rounded-full border border-line bg-white px-3 py-1.5 text-xs">
      <span
        className={`h-2 w-2 rounded-full ${
          status === "SENT"
            ? "bg-blue-500"
            : status === "CONFIRMED"
              ? "bg-violet-500"
              : status === "PROCESSING"
                ? "bg-amber"
                : status === "DISPATCHED"
                  ? "bg-indigo-500"
                  : "bg-orange-500"
        }`}
      />

      <span className="font-medium text-muted">
        {formatStatus(status)}
      </span>

      <span className="font-bold tabular-nums text-ink">
        {count ?? 0}
      </span>
    </div>
  );
}

function OrderStepper({ status }) {
  const activeIndex = getStepIndex(status);

  return (
    <div className="flex min-w-[280px] items-center">
      {STATUS_STEPS.map((step, index) => {
        const completed = activeIndex >= 0 && index <= activeIndex;
        const current = index === activeIndex;

        return (
          <div key={step.key} className="flex min-w-0 flex-1 items-center">
            <div className="flex min-w-0 flex-col items-center">
              <span
                className={`flex h-6 w-6 items-center justify-center rounded-full border-2 text-[10px] font-bold transition-colors ${
                  completed
                    ? "border-amber bg-amber text-ink"
                    : "border-line bg-white text-muted"
                } ${current ? "ring-4 ring-amber/15" : ""}`}
                aria-label={`${step.label}${completed ? " completed" : " pending"}`}
              >
                {completed ? "✓" : index + 1}
              </span>

              <span
                className={`mt-1.5 whitespace-nowrap text-[10px] ${
                  current
                    ? "font-bold text-ink"
                    : completed
                      ? "font-medium text-text"
                      : "text-muted"
                }`}
              >
                {step.label}
              </span>
            </div>

            {index < STATUS_STEPS.length - 1 && (
              <div
                className={`mb-5 h-0.5 min-w-2 flex-1 ${
                  index < activeIndex ? "bg-amber" : "bg-line"
                }`}
              />
            )}
          </div>
        );
      })}
    </div>
  );
}

function LiveOrderRow({ order, highlighted, onClick }) {
  const progress = getProgress(order);

  return (
    <button
      type="button"
      onClick={onClick}
      className={`w-full rounded-xl border p-4 text-left transition-all duration-300 hover:border-amber/60 hover:bg-sand/40 ${
        highlighted
          ? "border-amber bg-amber/10 shadow-[0_0_0_3px_rgba(233,162,59,0.12)]"
          : "border-line-soft bg-white"
      }`}
    >
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <span className="font-mono text-sm font-bold text-ink">
              {order.poNumber}
            </span>

            {order.autoGenerated && (
              <span className="rounded-md bg-violet-50 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wide text-violet-700">
                Auto
              </span>
            )}
          </div>

          <p className="mb-0 mt-1 text-sm text-muted">
            {order.supplierName}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <span
            className={`rounded-full border px-2.5 py-1 text-xs font-semibold ${
              STATUS_STYLES[order.status] ??
              "border-line bg-sand text-muted"
            }`}
          >
            {formatStatus(order.status)}
          </span>

          {order.late && (
            <span className="rounded-full bg-red-50 px-2.5 py-1 text-xs font-bold text-red-700">
              Late
            </span>
          )}
        </div>
      </div>

      <div className="mt-5 overflow-x-auto pb-1">
        <OrderStepper status={order.status} />
      </div>

      <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-[1fr_auto] sm:items-end">
        <div>
          <div className="mb-2 flex items-center justify-between gap-3 text-xs">
            <span className="font-medium text-muted">
              Order progress
            </span>

            <span className="font-bold tabular-nums text-ink">
              {formatQuantity(order.deliveredQty)} of{" "}
              {formatQuantity(order.orderedQty)} delivered
            </span>
          </div>

          <div
            className="h-3.5 overflow-hidden rounded-full border border-line bg-line-soft"
            role="progressbar"
            aria-valuenow={progress}
            aria-valuemin={0}
            aria-valuemax={100}
            aria-label={`Order progress ${progress}%`}
          >
            <div
              className={`h-full rounded-full transition-[width] duration-700 ease-out ${
                progress >= 100 ? "bg-success" : progress > 0 ? "progress-stripes bg-amber-dark" : "bg-transparent"
              }`}
              style={{ width: `${progress}%` }}
            />
          </div>

          <p className={`mb-0 mt-1.5 text-right text-sm font-bold tabular-nums ${
            progress >= 100 ? "text-success" : progress > 0 ? "text-amber-dark" : "text-muted"
          }`}>
            {Number.isInteger(progress) ? progress : progress.toFixed(1)}%
            {order.status === "DISPATCHED" && (
              <span className="ml-1 font-semibold text-muted">· on the way</span>
            )}
          </p>
        </div>

        <div className="flex items-center gap-2 text-xs text-muted sm:justify-end">
          <Clock3 size={14} aria-hidden="true" />

          <span>
            Expected:{" "}
            <strong className="font-semibold text-ink">
              {formatDate(order.expectedDeliveryDate)}
            </strong>
          </span>
        </div>
      </div>
    </button>
  );
}

function elapsedLabel(date, tick) {
  if (!date) return "Waiting for update";

  const seconds = Math.max(
    0,
    Math.floor((tick - date.getTime()) / 1000)
  );

  if (seconds < 60) return `updated ${seconds}s ago`;

  const minutes = Math.floor(seconds / 60);

  if (minutes < 60) return `updated ${minutes}m ago`;

  return `updated ${Math.floor(minutes / 60)}h ago`;
}

export default function LiveOrders() {
  const navigate = useNavigate();

  const [orders, setOrders] = useState([]);
  const [statusCounts, setStatusCounts] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [updatedAt, setUpdatedAt] = useState(null);
  const [tick, setTick] = useState(Date.now());
  const [highlightedIds, setHighlightedIds] = useState([]);

  const previousStatuses = useRef(new Map());
  const highlightTimers = useRef(new Map());

  const loadOrders = useCallback(async () => {
    try {
      const response = await api.get("/dashboard/live-orders");
      const data = unwrap(response);

      const nextOrders = data?.orders ?? [];
      const nextStatuses = new Map(
        nextOrders.map((order) => [
          order.poId,
          order.status,
        ])
      );

      const changedIds = nextOrders
        .filter((order) => {
          const previousStatus = previousStatuses.current.get(order.poId);

          return (
            previousStatus !== undefined &&
            previousStatus !== order.status
          );
        })
        .map((order) => order.poId);

      if (changedIds.length) {
        setHighlightedIds((current) => [
          ...new Set([...current, ...changedIds]),
        ]);

        changedIds.forEach((id) => {
          const existingTimer = highlightTimers.current.get(id);

          if (existingTimer) clearTimeout(existingTimer);

          const timer = setTimeout(() => {
            setHighlightedIds((current) =>
              current.filter((item) => item !== id)
            );

            highlightTimers.current.delete(id);
          }, HIGHLIGHT_DURATION);

          highlightTimers.current.set(id, timer);
        });
      }

      previousStatuses.current = nextStatuses;

      setOrders(nextOrders);
      setStatusCounts(data?.statusCounts ?? {});
      setUpdatedAt(new Date());
      setError("");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let pollTimer;
    let active = true;

    const load = () => {
      if (active && !document.hidden) {
        loadOrders();
      }
    };

    const startPolling = () => {
      clearInterval(pollTimer);
      load();
      pollTimer = setInterval(load, POLL_INTERVAL);
    };

    const stopPolling = () => {
      clearInterval(pollTimer);
    };

    const handleVisibility = () => {
      if (document.hidden) {
        stopPolling();
      } else {
        startPolling();
      }
    };

    startPolling();
    document.addEventListener("visibilitychange", handleVisibility);

    return () => {
      active = false;
      stopPolling();

      document.removeEventListener(
        "visibilitychange",
        handleVisibility
      );

      highlightTimers.current.forEach((timer) => clearTimeout(timer));
      highlightTimers.current.clear();
    };
  }, [loadOrders]);

  useEffect(() => {
    const timer = setInterval(() => setTick(Date.now()), 1000);

    return () => clearInterval(timer);
  }, []);

  const retry = () => {
    setLoading(true);
    loadOrders();
  };

  return (
    <Card className="min-w-0">
      <div className="mb-5 flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="m-0 font-display text-lg font-bold text-ink">
              Live purchase orders
            </h2>

            <span className="inline-flex items-center gap-1.5 rounded-full bg-green-50 px-2.5 py-1 text-[10px] font-bold uppercase tracking-wide text-green-700">
              <Radio size={12} className="animate-pulse" />
              Live
            </span>
          </div>

          <p className="mb-0 mt-1 text-sm text-muted">
            Monitor order status and delivery progress.
          </p>
        </div>

        <div className="flex items-center gap-2 text-xs text-muted">
          <RefreshCw size={13} className={loading ? "animate-spin" : ""} />

          <span>{elapsedLabel(updatedAt, tick)}</span>
        </div>
      </div>

      <div className="mb-5 flex flex-wrap gap-2">
        {OPEN_STATUSES.map((status) => (
          <StatusChip
            key={status}
            status={status}
            count={statusCounts[status]}
          />
        ))}
      </div>

      {error && (
        <div
          className="mb-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E9C9C1] bg-[#FBEFEC] px-4 py-3 text-sm text-danger"
          role="alert"
        >
          <span className="inline-flex items-center gap-2">
            <AlertCircle size={16} />
            {error}
          </span>

          <Button
            variant="secondary"
            icon={RefreshCw}
            onClick={retry}
          >
            Retry
          </Button>
        </div>
      )}

      {loading && orders.length === 0 ? (
        <Skeleton rows={3} />
      ) : orders.length === 0 ? (
        <EmptyState
          title="No open purchase orders"
          text="New purchase orders will appear here automatically when they are sent to suppliers."
        />
      ) : (
        <div className="space-y-3">
          {orders.map((order) => (
            <LiveOrderRow
              key={order.poId}
              order={order}
              highlighted={highlightedIds.includes(order.poId)}
              onClick={() =>
                navigate(`/purchase-orders/${order.poId}`)
              }
            />
          ))}
        </div>
      )}
    </Card>
  );
}
