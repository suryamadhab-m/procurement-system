import { useEffect, useMemo, useState } from "react";
import { Link, useParams } from "react-router-dom";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import StatusBadge from "../components/ui/StatusBadge";
import PoChat from "../components/po/PoChat";
import ReturnsPanel from "../components/po/ReturnsPanel";
import { useToast } from "../components/ui/toastContext";
import { LoadingCard } from "../components/ui/Skeleton";

const STEPS = [
  { status: "SENT", label: "Sent" },
  { status: "CONFIRMED", label: "Accepted" },
  { status: "PROCESSING", label: "Processing" },
  { status: "DISPATCHED", label: "Dispatched" },
  { status: "DELIVERED", label: "Delivered" },
];

function formatAmount(amount, currency = "INR") {
  if (amount == null) return "—";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency,
    maximumFractionDigits: 2,
  }).format(amount);
}

function formatDate(value) {
  if (!value) return "—";
  return new Date(value).toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

function nextAction(status) {
  if (status === "SENT") return "Accept order";
  if (status === "CONFIRMED") return "Start processing";
  if (status === "PROCESSING") return "Mark dispatched";
  if (status === "DISPATCHED" || status === "PARTIALLY_DELIVERED") return "Record delivery";
  return null;
}

export default function SupplierOrderDetail() {
  const { id } = useParams();
  const toast = useToast();
  const [order, setOrder] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [dialog, setDialog] = useState("");
  const [trackingReference, setTrackingReference] = useState("");
  const [deliveryQuantities, setDeliveryQuantities] = useState({});
  const [rejectReason, setRejectReason] = useState("");
  const [actionError, setActionError] = useState("");

  useEffect(() => {
    let active = true;

    api.get(`/supplier/orders/${id}`)
      .then((response) => {
        if (active) setOrder(unwrap(response));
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
  }, [id]);

  const currentStep = useMemo(() => {
    if (!order) return -1;
    if (order.status === "PARTIALLY_DELIVERED") return 3;
    if (order.status === "CLOSED") return 4;
    return STEPS.findIndex((step) => step.status === order.status);
  }, [order]);

  // Reload after a return is answered: an accepted replacement changes what is still to deliver
  const reloadOrder = async () => {
    try {
      setOrder(unwrap(await api.get(`/supplier/orders/${id}`)));
    } catch (err) {
      toast(errorMessage(err), "error");
    }
  };

  const runAction = async (path, body, successMessage) => {
    setBusy(true);
    setActionError("");
    try {
      const response = await api.post(`/supplier/orders/${id}/${path}`, body);
      setOrder(unwrap(response));
      setDialog("");
      toast(successMessage, "success");
    } catch (err) {
      const message = errorMessage(err);
      setActionError(message);
      toast(message, "error");
    } finally {
      setBusy(false);
    }
  };

  const handleNextStep = () => {
    if (order.status === "SENT") {
      runAction("accept", undefined, "Order accepted.");
    } else if (order.status === "CONFIRMED") {
      runAction("processing", undefined, "Processing started.");
    } else if (order.status === "PROCESSING") {
      setTrackingReference(order.trackingReference || "");
      setActionError("");
      setDialog("dispatch");
    } else if (order.status === "DISPATCHED" || order.status === "PARTIALLY_DELIVERED") {
      setDeliveryQuantities({});
      setActionError("");
      setDialog("delivery");
    }
  };

  const openReject = () => {
    setRejectReason("");
    setActionError("");
    setDialog("reject");
  };

  const submitReject = (event) => {
    event.preventDefault();
    runAction("reject", { reason: rejectReason.trim() },
      "Order rejected. The procurement team has been told and another supplier will be chosen.");
  };

  const submitDispatch = (event) => {
    event.preventDefault();
    runAction("dispatch", { trackingReference: trackingReference.trim() }, "Order marked as dispatched.");
  };

  const submitDelivery = (event) => {
    event.preventDefault();
    const lines = Object.entries(deliveryQuantities)
      .filter(([, quantity]) => Number(quantity) > 0)
      .map(([poItemId, quantityReceived]) => ({
        poItemId: Number(poItemId),
        quantityReceived: Number(quantityReceived),
      }));

    if (lines.length === 0) {
      setActionError("Enter a delivered quantity for at least one item.");
      return;
    }

    runAction("deliveries", { lines }, "Delivery quantities recorded.");
  };

  if (loading) {
    return <LoadingCard label="Loading order" />;
  }

  if (error || !order) {
    return (
      <div className="space-y-4">
        <Link to="/supplier/orders" className="text-sm font-semibold text-ink underline">Back to My orders</Link>
        <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error || "Purchase order not found."}
        </div>
      </div>
    );
  }

  const actionLabel = nextAction(order.status);

  return (
    <div className="space-y-6">
      <PageHeader
        title={order.poNumber}
        subtitle="Purchase order details and fulfillment status"
        actions={actionLabel && (
          <div className="flex flex-wrap gap-2">
            {order.status === "SENT" && (
              <button
                type="button"
                onClick={openReject}
                disabled={busy}
                className="cursor-pointer rounded-[10px] border border-red-300 bg-white px-5 py-3 text-sm font-semibold text-red-700 disabled:opacity-60"
              >
                Reject order
              </button>
            )}
            <button
              type="button"
              onClick={handleNextStep}
              disabled={busy}
              className="cursor-pointer rounded-[10px] bg-ink px-5 py-3 text-sm font-semibold text-white disabled:opacity-60"
            >
              {actionLabel}
            </button>
          </div>
        )}
      />

      <Link to="/supplier/orders" className="inline-block text-sm font-semibold text-ink underline">
        ← Back to My orders
      </Link>

      {order.status === "CANCELLED" ? (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          This purchase order was cancelled.
        </div>
      ) : (
        <section className="rounded-xl border border-line bg-white p-5">
          <h2 className="m-0 text-sm font-semibold text-ink">Order progress</h2>
          <ol aria-label="Order progress" className="mt-5 grid grid-cols-2 gap-3 sm:grid-cols-5">
            {STEPS.map((step, index) => {
              const complete = index <= currentStep;
              return (
                <li key={step.status} className="flex items-center gap-2 text-sm">
                  <span
                    aria-current={
                      index === currentStep && order.status !== "PARTIALLY_DELIVERED"
                        ? "step"
                        : undefined
                    }
                    className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-xs font-bold ${
                      complete ? "bg-ink text-white" : "bg-sand text-muted"
                    }`}
                  >
                    {index + 1}
                  </span>
                  <span className={complete ? "font-semibold text-ink" : "text-muted"}>{step.label}</span>
                </li>
              );
            })}
          </ol>
          {order.status === "PARTIALLY_DELIVERED" && (
            <p role="status" className="mb-0 mt-3 text-sm font-medium text-amber-700">Partially delivered</p>
          )}
        </section>
      )}

      <section className="grid gap-4 rounded-xl border border-line bg-white p-5 sm:grid-cols-2 lg:grid-cols-4">
        <div><p className="m-0 text-xs text-muted">Status</p><div className="mt-2"><StatusBadge status={order.status} /></div></div>
        <div><p className="m-0 text-xs text-muted">Order date</p><p className="mb-0 mt-2 font-semibold text-ink">{formatDate(order.orderDate)}</p></div>
        <div><p className="m-0 text-xs text-muted">Expected delivery</p><p className="mb-0 mt-2 font-semibold text-ink">{formatDate(order.expectedDeliveryDate)}</p></div>
        <div><p className="m-0 text-xs text-muted">Total</p><p className="mb-0 mt-2 font-semibold text-ink">{formatAmount(order.grandTotal, order.currency)}</p></div>
        <div><p className="m-0 text-xs text-muted">Payment terms</p><p className="mb-0 mt-2 text-text">{order.paymentTerms || "—"}</p></div>
        <div><p className="m-0 text-xs text-muted">Delivery address</p><p className="mb-0 mt-2 text-text">{order.deliveryAddress || "—"}</p></div>
        <div><p className="m-0 text-xs text-muted">Tracking reference</p><p className="mb-0 mt-2 text-text">{order.trackingReference || "—"}</p></div>
        <div><p className="m-0 text-xs text-muted">Dispatched</p><p className="mb-0 mt-2 text-text">{formatDate(order.dispatchedAt)}</p></div>
      </section>

      <section className="overflow-x-auto rounded-xl border border-line bg-white p-5">
        <h2 className="mb-4 mt-0 font-display text-lg font-bold text-ink">Items</h2>
        <table className="w-full min-w-[640px] border-collapse text-sm">
          <thead className="text-left text-xs text-muted">
            <tr>
              <th className="px-2 py-2 font-semibold">Item</th>
              <th className="px-2 py-2 text-right font-semibold">Ordered</th>
              <th className="px-2 py-2 text-right font-semibold">Delivered</th>
              <th className="px-2 py-2 text-right font-semibold">Unit price</th>
              <th className="px-2 py-2 text-right font-semibold">Line total</th>
            </tr>
          </thead>
          <tbody>
            {(order.items || []).map((item) => (
              <tr key={item.id} className="border-t border-line-soft">
                <td className="px-2 py-3 font-medium text-ink">{item.itemName}</td>
                <td className="px-2 py-3 text-right text-text">{item.quantity} {item.unit}</td>
                <td className="px-2 py-3 text-right text-text">{item.receivedQuantity ?? 0} {item.unit}</td>
                <td className="px-2 py-3 text-right text-text">{formatAmount(item.unitPrice, order.currency)}</td>
                <td className="px-2 py-3 text-right text-text">{formatAmount(item.lineTotal, order.currency)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      {dialog && (
        <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/40 p-4">
          <section
            role="dialog"
            aria-modal="true"
            aria-labelledby="supplier-action-title"
            className="max-h-[90vh] w-full max-w-xl overflow-y-auto rounded-2xl bg-white p-6 shadow-xl"
          >
            <h2 id="supplier-action-title" className="m-0 font-display text-xl font-bold text-ink">
              {dialog === "dispatch" ? "Dispatch order" : dialog === "reject" ? "Reject order" : "Record delivery"}
            </h2>
            {actionError && (
              <div role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
                {actionError}
              </div>
            )}

            {dialog === "reject" ? (
              <form className="mt-5 space-y-4" onSubmit={submitReject}>
                <p className="m-0 text-sm text-muted">
                  Reject {order.poNumber} if you cannot supply it. The order is cancelled, the reserved stock goes
                  back to your catalog, and the company chooses another supplier.
                </p>
                <label className="block text-sm font-medium text-text" htmlFor="reject-reason">
                  Reason
                  <textarea
                    id="reject-reason"
                    name="reason"
                    rows={3}
                    maxLength={450}
                    required
                    value={rejectReason}
                    onChange={(event) => setRejectReason(event.target.value)}
                    placeholder="e.g. Not enough stock to deliver by the expected date"
                    className="mt-2 w-full rounded-lg border border-line px-3 py-2 outline-none focus:border-amber"
                  />
                </label>
                <div className="flex justify-end gap-3">
                  <button type="button" onClick={() => setDialog("")} disabled={busy} className="cursor-pointer rounded-lg border border-line px-4 py-2 text-sm font-semibold text-ink">Cancel</button>
                  <button type="submit" disabled={busy || !rejectReason.trim()} className="cursor-pointer rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-60">{busy ? "Rejecting…" : "Reject order"}</button>
                </div>
              </form>
            ) : dialog === "dispatch" ? (
              <form className="mt-5 space-y-4" onSubmit={submitDispatch}>
                <label className="block text-sm font-medium text-text" htmlFor="tracking-reference">
                  Tracking number
                  <input
                    id="tracking-reference"
                    name="trackingReference"
                    type="text"
                    maxLength={100}
                    required
                    value={trackingReference}
                    onChange={(event) => setTrackingReference(event.target.value)}
                    className="mt-2 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber"
                  />
                </label>
                <div className="flex justify-end gap-3">
                  <button type="button" onClick={() => setDialog("")} disabled={busy} className="cursor-pointer rounded-lg border border-line px-4 py-2 text-sm font-semibold text-ink">Cancel</button>
                  <button type="submit" disabled={busy || !trackingReference.trim()} className="cursor-pointer rounded-lg bg-ink px-4 py-2 text-sm font-semibold text-white disabled:opacity-60">{busy ? "Saving…" : "Mark dispatched"}</button>
                </div>
              </form>
            ) : (
              <form className="mt-5 space-y-4" onSubmit={submitDelivery}>
                {(order.items || []).map((item) => {
                  const remaining = Number(item.quantity) - Number(item.receivedQuantity || 0);
                  if (remaining <= 0) return null;
                  return (
                    <label key={item.id} className="grid grid-cols-[1fr_130px] items-center gap-3 text-sm text-text" htmlFor={`received-${item.id}`}>
                      <span>
                        <span className="block font-medium text-ink">{item.itemName}</span>
                        <span className="text-xs text-muted">Remaining: {remaining} {item.unit}</span>
                      </span>
                      <input
                        id={`received-${item.id}`}
                        type="number"
                        min="0"
                        max={remaining}
                        step="0.01"
                        value={deliveryQuantities[item.id] || ""}
                        onChange={(event) => setDeliveryQuantities({
                          ...deliveryQuantities,
                          [item.id]: event.target.value,
                        })}
                        className="h-10 w-full rounded-lg border border-line px-3 text-right outline-none focus:border-amber"
                      />
                    </label>
                  );
                })}
                <div className="flex justify-end gap-3 pt-2">
                  <button type="button" onClick={() => setDialog("")} disabled={busy} className="cursor-pointer rounded-lg border border-line px-4 py-2 text-sm font-semibold text-ink">Cancel</button>
                  <button type="submit" disabled={busy} className="cursor-pointer rounded-lg bg-ink px-4 py-2 text-sm font-semibold text-white disabled:opacity-60">{busy ? "Saving…" : "Record delivery"}</button>
                </div>
              </form>
            )}
          </section>
        </div>
      )}

      {["PARTIALLY_DELIVERED", "DELIVERED", "CLOSED"].includes(order.status) && (
        <ReturnsPanel poId={id} mode="supplier" onChange={reloadOrder} />
      )}

      <PoChat poId={id} otherSide="the procurement team" />
    </div>
  );
}
