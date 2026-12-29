import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { Check, CircleDashed, Download, X } from "lucide-react";
import { openDeliveryReceipt } from "../../lib/receipt";
import api, { unwrap } from "../../api/client";
import { formatDateTime } from "../../lib/format";

// The whole journey of a request on one line: created → approvals → PO → delivered → paid.
// GET /api/requisitions/{id}/journey. Shown on the requisition page and on the PO page.
const DOT = {
  DONE: "bg-ink text-white border-ink",
  CURRENT: "bg-amber text-ink border-amber journey-pulse",
  UPCOMING: "bg-white text-muted border-line",
  STOPPED: "bg-danger text-white border-danger",
  SKIPPED: "bg-white text-muted border-dashed border-line",
};

function StageIcon({ state, index }) {
  if (state === "DONE") return <Check size={16} strokeWidth={3} aria-hidden="true" />;
  if (state === "STOPPED") return <X size={16} strokeWidth={3} aria-hidden="true" />;
  if (state === "SKIPPED") return <CircleDashed size={15} aria-hidden="true" />;
  return <span className="text-xs font-bold">{index + 1}</span>;
}

export default function JourneyTimeline({ requisitionId, showPoLink = false, showPrLink = false }) {
  const [journey, setJourney] = useState(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (!requisitionId) return undefined;
    let alive = true;
    api.get(`/requisitions/${requisitionId}/journey`)
      .then((response) => alive && setJourney(unwrap(response)))
      .catch(() => alive && setFailed(true));
    return () => {
      alive = false;
    };
  }, [requisitionId]);

  if (failed) return null;          // the page still works without the timeline

  return (
    <section className="rounded-2xl border border-line bg-white p-5" aria-label="Request journey">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="m-0 font-display text-lg font-bold text-ink">Journey</h2>
        {journey && (
          <div className="flex flex-wrap items-center gap-3 text-sm">
            <span className="rounded-full bg-amber/15 px-3 py-1 font-semibold text-amber-dark">
              Now: {journey.currentLabel}
            </span>
            {journey.delivery && (
              <button
                type="button"
                onClick={() => openDeliveryReceipt(journey)}
                className="inline-flex cursor-pointer items-center gap-1.5 rounded-lg border border-line px-3 py-1 font-semibold text-ink hover:border-ink"
              >
                <Download size={14} aria-hidden="true" /> Delivery receipt
              </button>
            )}
            {showPoLink && journey.purchaseOrderId && (
              <Link to={`/purchase-orders/${journey.purchaseOrderId}`} className="font-semibold text-ink underline">
                Open {journey.poNumber}
              </Link>
            )}
            {showPrLink && (
              <Link to={`/requisitions/${journey.requisitionId}`} className="font-semibold text-ink underline">
                Open {journey.prNumber}
              </Link>
            )}
          </div>
        )}
      </div>

      {!journey ? (
        <div className="mt-5 flex gap-6 overflow-hidden" role="status" aria-label="Loading journey">
          {Array.from({ length: 6 }).map((_, i) => (
            <div key={i} className="flex w-28 shrink-0 flex-col items-center gap-2">
              <div className="shimmer h-9 w-9 rounded-full" />
              <div className="shimmer h-3 w-20 rounded" />
              <div className="shimmer h-3 w-14 rounded" />
            </div>
          ))}
        </div>
      ) : (
        <ol className="mt-5 flex overflow-x-auto pb-2">
          {journey.stages.map((stage, index) => {
            const last = index === journey.stages.length - 1;
            const lineDone = stage.state === "DONE" || stage.state === "SKIPPED";
            return (
              <li
                key={`${stage.key}-${index}`}
                className="relative flex w-32 shrink-0 flex-col items-center px-1 text-center"
                aria-current={stage.state === "CURRENT" ? "step" : undefined}
              >
                {!last && (
                  <span
                    aria-hidden="true"
                    className={`absolute left-1/2 top-[18px] h-0.5 w-full ${lineDone ? "bg-ink" : "bg-line"}`}
                  />
                )}
                <span
                  className={`relative z-10 flex h-9 w-9 items-center justify-center rounded-full border-2 ${DOT[stage.state] ?? DOT.UPCOMING}`}
                >
                  <StageIcon state={stage.state} index={index} />
                </span>
                <span
                  className={`mt-2 text-xs font-semibold leading-tight ${
                    stage.state === "UPCOMING" || stage.state === "SKIPPED" ? "text-muted" : stage.state === "STOPPED" ? "text-danger" : "text-ink"
                  }`}
                >
                  {stage.label}
                </span>
                {stage.at && <span className="mt-1 text-[11px] text-muted">{formatDateTime(stage.at)}</span>}
                {stage.by && <span className="mt-0.5 text-[11px] text-muted">{stage.by}</span>}
                {stage.note && (
                  <span className={`mt-0.5 text-[11px] ${stage.state === "CURRENT" ? "font-semibold text-amber-dark" : "text-muted"}`}>
                    {stage.note}
                  </span>
                )}
              </li>
            );
          })}
        </ol>
      )}
    </section>
  );
}
