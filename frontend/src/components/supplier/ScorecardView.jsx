import { CircleAlert, Clock, MessageSquareWarning, Package, Star, Truck } from "lucide-react";
import { formatDate } from "../../lib/format";

// Shows a supplier scorecard (GET /api/supplier/scorecard or /api/suppliers/{id}/scorecard).
// Used in the supplier portal and on the Suppliers page.
function Tile({ icon: Icon, label, value, hint, tone = "ink" }) {
  const tones = {
    ink: "text-ink",
    good: "text-success",
    warn: "text-amber-dark",
    bad: "text-danger",
  };
  return (
    <div className="hover-lift rounded-xl border border-line bg-white p-4">
      <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-muted">
        <Icon size={14} aria-hidden="true" /> {label}
      </div>
      <p className={`mt-2 text-2xl font-bold ${tones[tone]}`}>{value}</p>
      {hint && <p className="mt-0.5 text-xs text-muted">{hint}</p>}
    </div>
  );
}

function Stars({ value }) {
  const rating = Number(value ?? 0);
  return (
    <span className="inline-flex" aria-label={`${rating.toFixed(1)} out of 5`}>
      {[1, 2, 3, 4, 5].map((n) => (
        <Star
          key={n}
          size={16}
          aria-hidden="true"
          className={n <= Math.round(rating) ? "fill-amber-400 text-amber-400" : "text-line"}
        />
      ))}
    </span>
  );
}

export default function ScorecardView({ card, supplierView = false }) {
  if (!card) return null;
  const rated = card.evaluations > 0;
  const rating = card.rating == null ? null : Number(card.rating);
  const ratingTone = rating == null ? "ink" : rating >= 4 ? "good" : rating >= Number(card.reviewRating) ? "warn" : "bad";
  const onTimeTone = card.onTimePercent == null ? "ink" : card.onTimePercent >= 80 ? "good" : card.onTimePercent >= 60 ? "warn" : "bad";

  return (
    <div className="space-y-4">
      {card.underReview && (
        <div role="alert" className="flex gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          <CircleAlert size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
          <div>
            <p className="m-0 font-semibold">Under review</p>
            <p className="m-0">
              {supplierView
                ? `Your rating is below ${card.reviewRating}/5. The company is reviewing the partnership — improve delivery and quality to stay active.`
                : `Rating is below the review limit of ${card.reviewRating}/5. Admin can suspend this supplier from the Suppliers list.`}
            </p>
          </div>
        </div>
      )}

      <div className="stagger grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        <Tile
          icon={Star}
          label="Rating"
          value={rating == null ? "—" : `${rating.toFixed(1)} / 5`}
          hint={rated ? `${card.evaluations} evaluation(s)` : "Not evaluated yet"}
          tone={ratingTone}
        />
        <Tile
          icon={Clock}
          label="On-time (evaluated)"
          value={card.onTimePercent == null ? "—" : `${card.onTimePercent}%`}
          hint="From delivery scores"
          tone={onTimeTone}
        />
        <Tile
          icon={Truck}
          label="Late deliveries"
          value={card.lateDeliveries}
          hint={card.lateDeliveries ? `Avg ${card.averageDelayDays} day(s) late` : "None after the expected date"}
          tone={card.lateDeliveries ? "warn" : "good"}
        />
        <Tile
          icon={Package}
          label="Orders"
          value={card.ordersTotal}
          hint={`${card.ordersDelivered} delivered · ${card.ordersOpen} open`}
        />
        <Tile
          icon={Star}
          label="Quality / Price"
          value={card.qualityAverage == null ? "—" : `${Number(card.qualityAverage).toFixed(1)} / ${Number(card.priceAverage).toFixed(1)}`}
          hint="Average scores out of 5"
        />
        <Tile
          icon={MessageSquareWarning}
          label="Complaints"
          value={card.complaints}
          hint="Raised about this supplier"
          tone={card.complaints ? "warn" : "good"}
        />
      </div>

      <div className="rounded-xl border border-line bg-white p-4">
        <h3 className="m-0 text-sm font-semibold text-ink">Recent evaluations</h3>
        {card.recentEvaluations.length === 0 ? (
          <p className="mt-2 text-sm text-muted">
            No evaluations yet. Procurement rates each order after delivery.
          </p>
        ) : (
          <ul className="mt-3 divide-y divide-line-soft">
            {card.recentEvaluations.map((e) => (
              <li key={`${e.poNumber}-${e.evaluatedOn}`} className="flex flex-wrap items-center justify-between gap-2 py-2.5 text-sm">
                <div>
                  <p className="m-0 font-semibold text-ink">{e.poNumber}</p>
                  <p className="m-0 text-xs text-muted">
                    {formatDate(e.evaluatedOn)} · On-time {e.onTime} · Quality {e.quality} · Price {e.price}
                    {e.remarks ? ` · “${e.remarks}”` : ""}
                  </p>
                </div>
                <span className="flex items-center gap-2">
                  <Stars value={e.overall} />
                  <span className="font-semibold">{Number(e.overall).toFixed(1)}</span>
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}
