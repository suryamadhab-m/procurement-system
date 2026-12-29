
import { useCallback, useMemo, useRef,useEffect, useState } from "react";
import { useParams } from "react-router-dom";

import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Button from "../components/ui/Button";
import StatusBadge from "../components/ui/StatusBadge";
import PoActions from "../components/po/PoActions";
import PoChat from "../components/po/PoChat";
import ReturnsPanel from "../components/po/ReturnsPanel";
import JourneyTimeline from "../components/ui/JourneyTimeline";
import { useCurrentUser } from "../components/layout/userContext";
import { useToast } from "../components/ui/toastContext";

const formatDate = (value) => {
  if (!value) return "—";
  return new Date(value).toLocaleDateString();
};

const formatMoney = (value, currency = "INR") =>
    new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: currency || "INR",
    }).format(Number(value || 0));

function getSelectionScores(note = "") {
  const match = note.match(
      /price\s+([\d.]+),\s*rating\s+([\d.]+),\s*on-time\s+([\d.]+),\s*delivery\s+([\d.]+)/
  );

  if (!match) return [];

  return [
    { label: "Price", score: Number(match[1]) },
    { label: "Supplier rating", score: Number(match[2]) },
    { label: "On-time performance", score: Number(match[3]) },
    { label: "Delivery time", score: Number(match[4]) },
  ];
}

export default function PurchaseOrderDetail() {
  const { id } = useParams();
  const toast = useToast();
  const me = useCurrentUser();
  const canChat = Boolean(me?.roles?.some((role) => role === "PROCUREMENT_OFFICER" || role === "ADMIN"));

  const [po, setPo] = useState(null);
  const [timeline, setTimeline] = useState([]);
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState(false);

  const [dialog, setDialog] = useState("");
  const evaluationRef = useRef(null);
  const receiptRef = useRef(null);

  useEffect(() => {
    if (dialog === "evaluation") {
      evaluationRef.current?.scrollIntoView({
        behavior: "smooth",
        block: "center",
      });
    }
  }, [dialog]);
  useEffect(() => {
    if (dialog === "receipt") {
      receiptRef.current?.scrollIntoView({
        behavior: "smooth",
        block: "center",
      });
    }
  }, [dialog]);
  const [remarks, setRemarks] = useState("");
  const [receiptQuantities, setReceiptQuantities] = useState({});
  const [evaluation, setEvaluation] = useState({
    onTimeScore: 5,
    qualityScore: 5,
    priceScore: 5,
    remarks: "",
  });

  const loadPurchaseOrder = useCallback(async () => {
    try {
      setLoading(true);

      const response = await api.get(`/purchase-orders/${id}`);
      const data = unwrap(response);

      setPo(data);

      const quantities = {};
      (data.items || []).forEach((item) => {
        quantities[item.id] = "";
      });
      setReceiptQuantities(quantities);

      const timelineResponse = await api.get(
          `/purchase-orders/${id}/timeline`
      );
      setTimeline(unwrap(timelineResponse) || []);
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }, [id, toast]);

  useEffect(() => {
    loadPurchaseOrder();
  }, [loadPurchaseOrder]);

  const updateStatus = async (status) => {
    try {
      setActionLoading(true);

      const payload = { status };

      if (status === "CANCELLED") {
        if (!remarks.trim()) {
          toast("Please enter a cancellation reason.", "error");
          return;
        }
        payload.remarks = remarks.trim();
      }

      const response = await api.patch(
          `/purchase-orders/${id}/status`,
          payload
      );

      setPo(unwrap(response));
      setDialog("");
      setRemarks("");
      toast("Purchase order status updated successfully.");
      await loadPurchaseOrder();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setActionLoading(false);
    }
  };

  const receiveGoods = async (event) => {
    event.preventDefault();

    const items = (po.items || [])
        .filter((item) => Number(receiptQuantities[item.id]) > 0)
        .map((item) => ({
          poItemId: item.id,
          quantityReceived: receiptQuantities[item.id],
        }));

    if (items.length === 0) {
      toast("Enter a received quantity for at least one item.", "error");
      return;
    }

    try {
      setActionLoading(true);

      await api.post(`/purchase-orders/${id}/receipts`, { items });

      toast("Goods receipt recorded successfully.");
      setDialog("");
      await loadPurchaseOrder();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setActionLoading(false);
    }
  };

  const evaluateSupplier = async (event) => {
    event.preventDefault();

    try {
      setActionLoading(true);

      await api.post(`/purchase-orders/${id}/evaluation`, evaluation);

      toast("Supplier evaluated successfully.");
      setDialog("");
      await loadPurchaseOrder();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setActionLoading(false);
    }
  };

  const sendReminder = async () => {
    try {
      setActionLoading(true);

      await api.post(`/purchase-orders/${id}/reminder`);

      toast("Reminder sent successfully.");
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setActionLoading(false);
    }
  };

  if (loading) {
    return (
        <div className="space-y-6" role="status" aria-label="Loading purchase order">
          <div className="shimmer h-10 w-64 rounded-lg" />
          <div className="shimmer h-36 rounded-2xl" />
          <div className="shimmer h-64 rounded-2xl" />
        </div>
    );
  }

  if (!po) {
    return <p className="text-danger">Purchase order could not be loaded.</p>;
  }

  return (
      <div className="space-y-6">
        <PageHeader
            title={po.poNumber || "Purchase order"}
            subtitle={`Purchase requisition: ${po.prNumber || "—"}`}
        />

        {po.requisitionId && (
            <JourneyTimeline key={`${po.id}-${po.status}`} requisitionId={po.requisitionId} showPrLink />
        )}

        {po.autoGenerated && (
            <Card>
              <div className="space-y-5">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h2 className="text-lg font-bold text-ink">
                      Automatic supplier selection
                    </h2>
                    <p className="text-sm text-muted">
                      Chosen by the system
                    </p>
                  </div>

                  <span className="rounded-full bg-blue-100 px-3 py-1 text-sm font-semibold text-blue-700">
          Auto selected
        </span>
                </div>

                <div>
                  <div className="mb-2 flex items-center justify-between">
          <span className="text-sm font-medium text-muted">
            Overall selection score
          </span>
                    <span className="text-2xl font-bold text-ink">
            {Number(po.selectionScore ?? 0).toFixed(2)}/100
          </span>
                  </div>

                  <div className="h-3 overflow-hidden rounded-full bg-gray-200">
                    <div
                        className="h-full rounded-full bg-blue-600"
                        style={{
                          width: `${Math.min(100, Math.max(0, Number(po.selectionScore ?? 0)))}%`,
                        }}
                    />
                  </div>
                </div>

                <div className="space-y-4">
                  <h3 className="font-semibold text-ink">
                    Score breakdown
                  </h3>

                  {getSelectionScores(po.selectionNote).map((item) => (
                      <div key={item.label}>
                        <div className="mb-1 flex justify-between text-sm">
                          <span className="text-muted">{item.label}</span>
                          <span className="font-semibold text-ink">
                {item.score.toFixed(0)}/100
              </span>
                        </div>

                        <div className="h-2 overflow-hidden rounded-full bg-gray-200">
                          <div
                              className="h-full rounded-full bg-indigo-500"
                              style={{
                                width: `${Math.min(100, Math.max(0, item.score))}%`,
                              }}
                          />
                        </div>
                      </div>
                  ))}
                </div>

                {po.selectionNote && (
                    <p className="border-t border-line pt-3 text-sm text-muted">
                      {po.selectionNote}
                    </p>
                )}
              </div>
            </Card>
        )}

        <Card>
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <p className="text-sm text-muted">Purchase order status</p>
              <div className="mt-2">
                <StatusBadge status={po.status} />
              </div>
            </div>

            <PoActions
                status={po.status}
                loading={actionLoading}
                onSend={() => updateStatus("SENT")}
                onConfirm={() => updateStatus("CONFIRMED")}
                supplierName={po.supplierName}
                onReceiveGoods={() => setDialog("receipt")}
                onClose={() => updateStatus("CLOSED")}
                onCancel={() => setDialog("cancel")}
                onRateSupplier={() => setDialog("evaluation")}
            />
          </div>

          <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            <div>
              <p className="text-sm text-muted">Supplier</p>
              <p className="font-semibold">{po.supplierName || "—"}</p>
              <p className="text-sm text-muted">{po.supplierCode || ""}</p>
            </div>

            <div>
              <p className="text-sm text-muted">Created by</p>
              <p className="font-semibold">{po.createdByName || "—"}</p>
            </div>

            <div>
              <p className="text-sm text-muted">Order date</p>
              <p className="font-semibold">{formatDate(po.orderDate)}</p>
            </div>

            <div>
              <p className="text-sm text-muted">Expected delivery</p>
              <p className="font-semibold">
                {formatDate(po.expectedDeliveryDate)}
              </p>
            </div>

            <div>
              <p className="text-sm text-muted">Payment terms</p>
              <p className="font-semibold">{po.paymentTerms || "—"}</p>
            </div>

            <div>
              <p className="text-sm text-muted">Delivery address</p>
              <p className="font-semibold">{po.deliveryAddress || "—"}</p>
            </div>
          </div>
        </Card>

        <Card>
          <h2 className="mb-4 text-lg font-bold text-ink">Order items</h2>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
              <tr className="border-b border-line text-muted">
                <th className="py-3 pr-4">Item</th>
                <th className="py-3 pr-4">Ordered</th>
                <th className="py-3 pr-4">Received</th>
                <th className="py-3 pr-4">Unit price</th>
                <th className="py-3 pr-4">Tax</th>
                <th className="py-3">Total</th>
              </tr>
              </thead>

              <tbody>
              {(po.items || []).map((item) => (
                  <tr key={item.id} className="border-b border-line">
                    <td className="py-3 pr-4 font-medium">
                      {item.itemName}
                    </td>
                    <td className="py-3 pr-4">
                      {item.quantity} {item.unit}
                    </td>
                    <td className="py-3 pr-4">
                      {item.receivedQuantity} {item.unit}
                    </td>
                    <td className="py-3 pr-4">
                      {formatMoney(item.unitPrice, po.currency)}
                    </td>
                    <td className="py-3 pr-4">{item.taxPercent}%</td>
                    <td className="py-3">
                      {formatMoney(item.lineTotal, po.currency)}
                    </td>
                  </tr>
              ))}

              {(!po.items || po.items.length === 0) && (
                  <tr>
                    <td colSpan="6" className="py-5 text-center text-muted">
                      No items found.
                    </td>
                  </tr>
              )}
              </tbody>
            </table>
          </div>

          <div className="ml-auto mt-6 max-w-sm space-y-2 text-sm">
            <div className="flex justify-between">
              <span className="text-muted">Subtotal</span>
              <span>{formatMoney(po.subTotal, po.currency)}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-muted">Tax amount</span>
              <span>{formatMoney(po.taxAmount, po.currency)}</span>
            </div>
            <div className="flex justify-between border-t border-line pt-3 text-base font-bold">
              <span>Grand total</span>
              <span>{formatMoney(po.grandTotal, po.currency)}</span>
            </div>
          </div>
        </Card>

        {(po.status === "SENT" ||
            po.status === "CONFIRMED" ||
            po.status === "PARTIALLY_DELIVERED") && (
            <Card>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h2 className="font-bold text-ink">Supplier reminder</h2>
                  <p className="text-sm text-muted">
                    Send a reminder to the supplier.
                  </p>
                </div>
                <Button
                    variant="secondary"
                    onClick={sendReminder}
                    loading={actionLoading}
                >
                  Send reminder
                </Button>
              </div>
            </Card>
        )}

        {["PARTIALLY_DELIVERED", "DELIVERED", "CLOSED"].includes(po.status) && (
            <ReturnsPanel
                poId={po.id ?? id}
                items={po.items || []}
                canRaise={canChat && ["PARTIALLY_DELIVERED", "DELIVERED"].includes(po.status)}
                canClose={canChat}
                onChange={loadPurchaseOrder}
            />
        )}

        {canChat && <PoChat poId={po.id ?? id} otherSide={po.supplierName || "supplier"} />}

        <Card>
          <h2 className="mb-4 text-lg font-bold text-ink">Order timeline</h2>

          {timeline.length === 0 ? (
              <p className="text-sm text-muted">No timeline entries found.</p>
          ) : (
              <div className="space-y-4">
                {timeline.map((entry, index) => (
                    <div
                        key={index}
                        className="border-l-2 border-line pl-4"
                    >
                      <p className="font-semibold">
                        {entry.from || "—"} → {entry.to || "—"}
                      </p>
                      <p className="text-sm text-muted">
                        {entry.who || "Unknown"} · {formatDate(entry.when)}
                      </p>
                      {entry.remarks && (
                          <p className="mt-1 text-sm">{entry.remarks}</p>
                      )}
                    </div>
                ))}
              </div>
          )}
        </Card>

        {dialog === "cancel" && (
            <Card>
              <h2 className="mb-3 font-bold text-ink">Cancel purchase order</h2>
              <form
                  onSubmit={(event) => {
                    event.preventDefault();
                    updateStatus("CANCELLED");
                  }}
                  className="space-y-3"
              >
            <textarea
                className="w-full rounded-xl border border-line p-3 text-sm"
                rows="3"
                maxLength="500"
                placeholder="Enter cancellation reason"
                value={remarks}
                onChange={(event) => setRemarks(event.target.value)}
                required
            />
                <div className="flex gap-3">
                  <Button type="submit" loading={actionLoading}>
                    Confirm cancellation
                  </Button>
                  <Button
                      type="button"
                      variant="secondary"
                      onClick={() => setDialog("")}
                  >
                    Back
                  </Button>
                </div>
              </form>
            </Card>
        )}

        {dialog === "receipt" && (
            <div ref={receiptRef}>
            <Card>
              <h2 className="mb-3 font-bold text-ink">Receive goods</h2>

              <form onSubmit={receiveGoods} className="space-y-4">
                {(po.items || []).map((item) => {
                  const remaining =
                      Number(item.quantity) - Number(item.receivedQuantity || 0);

                  return (
                      <div
                          key={item.id}
                          className="grid gap-2 sm:grid-cols-2"
                      >
                        <div>
                          <p className="font-medium">{item.itemName}</p>
                          <p className="text-sm text-muted">
                            Remaining: {remaining} {item.unit}
                          </p>
                        </div>
                        <input
                            type="number"
                            min="0.01"
                            max={remaining}
                            step="0.01"
                            className="rounded-xl border border-line px-3 py-2"
                            placeholder="Quantity received"
                            value={receiptQuantities[item.id] ?? ""}
                            onChange={(event) =>
                                setReceiptQuantities((previous) => ({
                                  ...previous,
                                  [item.id]: event.target.value,
                                }))
                            }
                        />
                      </div>
                  );
                })}

                <div className="flex gap-3">
                  <Button type="submit" loading={actionLoading}>
                    Submit receipt
                  </Button>
                  <Button
                      type="button"
                      variant="secondary"
                      onClick={() => setDialog("")}
                  >
                    Back
                  </Button>
                </div>
              </form>
            </Card>
            </div>
        )}

        {dialog === "evaluation" && (
            <div ref={evaluationRef}>
            <Card>
              <h2 className="mb-3 font-bold text-ink">Evaluate supplier</h2>

              <form onSubmit={evaluateSupplier} className="space-y-4">
                {[
                  ["onTimeScore", "On-time delivery"],
                  ["qualityScore", "Quality"],
                  ["priceScore", "Price"],
                ].map(([field, label]) => (
                    <label key={field} className="block">
                <span className="mb-1 block text-sm font-medium">
                  {label} (1–5)
                </span>
                      <select
                          className="w-full rounded-xl border border-line p-2"
                          min="1"
                          max="5"
                          value={evaluation[field]}
                          onChange={(event) =>
                              setEvaluation((previous) => ({
                                ...previous,
                                [field]: Number(event.target.value),
                              }))
                          }
                      >
                        {[1, 2, 3, 4, 5].map((score) => (
                            <option key={score} value={score}>
                              {score}
                            </option>
                        ))}
                      </select>
                    </label>
                ))}

                <textarea
                    className="w-full rounded-xl border border-line p-3 text-sm"
                    rows="3"
                    maxLength="500"
                    placeholder="Remarks (optional)"
                    value={evaluation.remarks}
                    onChange={(event) =>
                        setEvaluation((previous) => ({
                          ...previous,
                          remarks: event.target.value,
                        }))
                    }
                />

                <div className="flex gap-3">
                  <Button type="submit" loading={actionLoading}>
                    Submit evaluation
                  </Button>
                  <Button
                      type="button"
                      variant="secondary"
                      onClick={() => setDialog("")}
                  >
                    Back
                  </Button>
                </div>
              </form>
            </Card>
            </div>
        )}
      </div>
  );
}
