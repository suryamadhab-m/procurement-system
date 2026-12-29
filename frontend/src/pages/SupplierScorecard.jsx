import { useEffect, useState } from "react";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import ScorecardView from "../components/supplier/ScorecardView";

// Supplier portal → Scorecard: how the company rates this supplier.
export default function SupplierScorecard() {
  const [card, setCard] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api.get("/supplier/scorecard")
      .then((response) => setCard(unwrap(response)))
      .catch((err) => setError(errorMessage(err)));
  }, []);

  return (
    <div className="space-y-6">
      <PageHeader
        title="My scorecard"
        subtitle={card ? `${card.supplierName} · ${card.supplierCode}` : "How the company rates your deliveries"}
      />
      {error ? (
        <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">{error}</div>
      ) : !card ? (
        <div className="grid gap-3 sm:grid-cols-3" role="status" aria-label="Loading">
          {Array.from({ length: 6 }).map((_, i) => <div key={i} className="shimmer h-24 rounded-xl" />)}
        </div>
      ) : (
        <ScorecardView card={card} supplierView />
      )}
    </div>
  );
}
