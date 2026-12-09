
import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";

import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Button from "../components/ui/Button";
import StatusBadge from "../components/ui/StatusBadge";

export default function PurchaseOrderDetail() {
  const { id } = useParams();
  const navigate = useNavigate();

  const [order, setOrder] = useState(null);
  const [timeline, setTimeline] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [actionLoading, setActionLoading] = useState(false);

  const [remarks, setRemarks] = useState("");
  const [receiptItems, setReceiptItems] = useState([]);
  const [evaluation, setEvaluation] = useState({
    onTimeScore: 5,
    qualityScore: 5,
    priceScore: 5,
    remarks: "",
  });

  useEffect(() => {
    loadOrder();
  }, [id]);

  async function loadOrder() {
    try {
      setLoading(true);
      setError("");

      const response = await api.get(`/purchase-orders/${id}`);
      const data = unwrap(response);

      setOrder(data);

      setReceiptItems(
          (data.items || []).map((item) => ({
            poItemId: item.id,
            quantityReceived: "",
          }))
      );

      try {
        const timelineResponse = await api.get(
            `/purchase-orders/${id}/timeline`
        );
        setTimeline(unwrap(timelineResponse) || []);
      } catch {
        setTimeline([]);
      }
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  async function updateStatus(status) {
    try {
      setActionLoading(true);
      setError("");

      await api.patch(`/purchase-orders/${id}/status`, {
        status,
        remarks,
      });

      setRemarks("");
      await loadOrder();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setActionLoading(false);
    }
  }

  async function recordReceipt() {
    try {
      setActionLoading(true);
      setError("");

      const items = receiptItems
          .filter((item) => Number(item.quantityReceived) > 0)
          .map((item) => ({
            poItemId: item.poItemId,
            quantityReceived: Number(item.quantityReceived),
          }));

      if (items.length === 0) {
        setError("Enter at least one received quantity.");
        return;
      }

      await api.post(`/purchase-orders/${id}/receipts`, { items });

      await loadOrder();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setActionLoading(false);
    }
  }

  async function submitEvaluation() {
    try {
      setActionLoading(true);
      setError("");

      await api.post(`/purchase-orders/${id}/evaluation`, evaluation);

      alert("Supplier evaluation submitted successfully.");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setActionLoading(false);
    }
  }

  async function sendReminder() {
    try {
      setActionLoading(true);
      setError("");

      const response = await api.post(
          `/purchase-orders/${id}/reminder`
      );

      alert(unwrap(response) || "Reminder sent successfully.");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setActionLoading(false);
    }
  }

  function formatAmount(value) {
    return `${order?.currency || "INR"} ${Number(value || 0).toLocaleString(
        "en-IN",
        { minimumFractionDigits: 2 }
    )}`;
  }

  if (loading) {
    return <p className="p-6 text-muted">Loading purchase order...</p>;
  }

  if (error && !order) {
    return (
        <div className="space-y-4">
          <p className="text-sm text-red-600">{error}</p>
          <Button onClick={() => navigate("/purchase-orders")}>
            Back to Purchase Orders
          </Button>
        </div>
    );
  }

  if (!order) {
    return <p className="p-6">Purchase order not found.</p>;
  }

  return (
      <div className="space-y-6">
        <PageHeader
            title={order.poNumber}
            subtitle="Purchase order details, supplier information and delivery tracking."
            actions={
              <Button onClick={() => navigate("/purchase-orders")}>
                Back to Orders
              </Button>
            }
        />

        {error && <p className="text-sm text-red-600">{error}</p>}

        <Card>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <p className="text-sm text-muted">Purchase Order Status</p>
              <div className="mt-2">
                <StatusBadge status={order.status} />
              </div>
            </div>

            <div>
              <p className="text-sm text-muted">Grand Total</p>
              <p className="mt-1 text-2xl font-bold text-ink">
                {formatAmount(order.grandTotal)}
              </p>
            </div>
          </div>
        </Card>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <Card>
            <h3 className="mb-4 font-semibold text-ink">Order Information</h3>
            <div className="space-y-3 text-sm">
              <Detail label="PO Number" value={order.poNumber} />
              <Detail label="PR Number" value={order.prNumber} />
              <Detail label="Order Date" value={order.orderDate} />
              <Detail label="Created By" value={order.createdByName} />
              <Detail label="Created At" value={order.createdAt} />
            </div>
          </Card>

          <Card>
            <h3 className="mb-4 font-semibold text-ink">Supplier Information</h3>
            <div className="space-y-3 text-sm">
              <Detail label="Supplier Name" value={order.supplierName} />
              <Detail label="Supplier Code" value={order.supplierCode} />
              <Detail label="Supplier ID" value={order.supplierId} />
              <Detail label="Requisition ID" value={order.requisitionId} />
            </div>
          </Card>

          <Card>
            <h3 className="mb-4 font-semibold text-ink">Delivery Information</h3>
            <div className="space-y-3 text-sm">
              <Detail
                  label="Expected Delivery"
                  value={order.expectedDeliveryDate}
              />
              <Detail label="Delivered At" value={order.deliveredAt} />
              <Detail
                  label="Supplier Confirmed At"
                  value={order.supplierConfirmedAt}
              />
              <Detail label="Delivery Address" value={order.deliveryAddress} />
              <Detail label="Payment Terms" value={order.paymentTerms} />
            </div>
          </Card>

          <Card>
            <h3 className="mb-4 font-semibold text-ink">Financial Summary</h3>
            <div className="space-y-3 text-sm">
              <Detail label="Subtotal" value={formatAmount(order.subTotal)} />
              <Detail label="Tax Amount" value={formatAmount(order.taxAmount)} />
              <div className="border-t border-line-soft pt-3">
                <Detail
                    label="Grand Total"
                    value={formatAmount(order.grandTotal)}
                    strong
                />
              </div>
            </div>
          </Card>
        </div>

        <Card>
          <h3 className="mb-4 font-semibold text-ink">Purchase Order Items</h3>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
              <tr className="border-b border-line-soft text-muted">
                <th className="p-3">Item</th>
                <th className="p-3">Quantity</th>
                <th className="p-3">Received</th>
                <th className="p-3">Unit Price</th>
                <th className="p-3">Tax %</th>
                <th className="p-3 text-right">Total</th>
              </tr>
              </thead>
              <tbody>
              {(order.items || []).map((item) => (
                  <tr key={item.id} className="border-b border-line-soft">
                    <td className="p-3 font-medium text-ink">
                      {item.itemName}
                    </td>
                    <td className="p-3">
                      {item.quantity} {item.unit}
                    </td>
                    <td className="p-3">{item.receivedQuantity ?? 0}</td>
                    <td className="p-3">{formatAmount(item.unitPrice)}</td>
                    <td className="p-3">{item.taxPercent}%</td>
                    <td className="p-3 text-right">
                      {formatAmount(item.lineTotal)}
                    </td>
                  </tr>
              ))}
              </tbody>
            </table>
          </div>
        </Card>

        <Card>
          <h3 className="mb-4 font-semibold text-ink">Purchase Order Actions</h3>

          <label className="mb-2 block text-sm text-muted">
            Remarks (optional, used when cancelling)
          </label>
          <textarea
              value={remarks}
              onChange={(e) => setRemarks(e.target.value)}
              className="mb-4 w-full rounded-lg border border-line-soft p-3 text-sm"
              rows={2}
              placeholder="Enter remarks..."
          />

          <div className="flex flex-wrap gap-3">
            {order.status === "CREATED" && (
                <Button disabled={actionLoading} onClick={() => updateStatus("SENT")}>
                  Send to Supplier
                </Button>
            )}

            {order.status === "SENT" && (
                <Button
                    disabled={actionLoading}
                    onClick={() => updateStatus("CONFIRMED")}
                >
                  Confirm Order
                </Button>
            )}

            {!["CLOSED", "CANCELLED"].includes(order.status) && (
                <>
                  <Button
                      disabled={actionLoading}
                      onClick={() => updateStatus("CANCELLED")}
                  >
                    Cancel Order
                  </Button>
                  <Button
                      disabled={actionLoading}
                      onClick={() => updateStatus("CLOSED")}
                  >
                    Close Order
                  </Button>
                </>
            )}

            <Button disabled={actionLoading} onClick={sendReminder}>
              Send Reminder
            </Button>
          </div>
        </Card>

        <Card>
          <h3 className="mb-4 font-semibold text-ink">Record Goods Receipt</h3>

          <p className="mb-4 text-sm text-muted">
            Enter the quantity received for each purchase order item.
          </p>

          <div className="space-y-4">
            {(order.items || []).map((item, index) => (
                <div
                    key={item.id}
                    className="grid grid-cols-1 items-center gap-3 border-b border-line-soft pb-4 sm:grid-cols-3"
                >
                  <div>
                    <p className="font-medium text-ink">{item.itemName}</p>
                    <p className="text-xs text-muted">
                      Ordered: {item.quantity} {item.unit} | Received:{" "}
                      {item.receivedQuantity ?? 0}
                    </p>
                  </div>

                  <input
                      type="number"
                      min="0.01"
                      step="0.01"
                      placeholder="Quantity received"
                      value={receiptItems[index]?.quantityReceived ?? ""}
                      onChange={(e) =>
                          setReceiptItems((previous) =>
                              previous.map((receipt, receiptIndex) =>
                                  receiptIndex === index
                                      ? { ...receipt, quantityReceived: e.target.value }
                                      : receipt
                              )
                          )
                      }
                      className="rounded-lg border border-line-soft px-3 py-2 text-sm"
                  />
                </div>
            ))}
          </div>

          <Button
              disabled={actionLoading || !order.items?.length}
              onClick={recordReceipt}
          >
            Record Receipt
          </Button>
        </Card>

        <Card>
          <h3 className="mb-4 font-semibold text-ink">Supplier Evaluation</h3>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            {[
              ["onTimeScore", "On-time Delivery"],
              ["qualityScore", "Product Quality"],
              ["priceScore", "Price"],
            ].map(([field, label]) => (
                <div key={field}>
                  <label className="mb-2 block text-sm text-muted">{label}</label>
                  <select
                      value={evaluation[field]}
                      onChange={(e) =>
                          setEvaluation((previous) => ({
                            ...previous,
                            [field]: Number(e.target.value),
                          }))
                      }
                      className="w-full rounded-lg border border-line-soft p-2"
                  >
                    {[1, 2, 3, 4, 5].map((score) => (
                        <option key={score} value={score}>
                          {score} / 5
                        </option>
                    ))}
                  </select>
                </div>
            ))}
          </div>

          <textarea
              value={evaluation.remarks}
              onChange={(e) =>
                  setEvaluation((previous) => ({
                    ...previous,
                    remarks: e.target.value,
                  }))
              }
              placeholder="Evaluation remarks..."
              className="mt-4 w-full rounded-lg border border-line-soft p-3 text-sm"
              rows={3}
          />

          <Button
              disabled={actionLoading}
              onClick={submitEvaluation}
          >
            Submit Evaluation
          </Button>
        </Card>

        <Card>
          <h3 className="mb-4 font-semibold text-ink">Order Timeline</h3>

          {timeline.length === 0 ? (
              <p className="text-sm text-muted">No timeline records available.</p>
          ) : (
              <div className="space-y-3">
                {timeline.map((entry, index) => (
                    <div
                        key={entry.id ?? index}
                        className="border-l-2 border-line-soft pl-4"
                    >
                      <p className="font-medium text-ink">
                        {entry.action || entry.status || entry.event || "Order update"}
                      </p>
                      <p className="text-xs text-muted">
                        {entry.createdAt || entry.timestamp || ""}
                      </p>
                      {entry.remarks && (
                          <p className="mt-1 text-sm text-muted">{entry.remarks}</p>
                      )}
                    </div>
                ))}
              </div>
          )}
        </Card>
      </div>
  );
}

function Detail({ label, value, strong = false }) {
  return (
      <div className="flex flex-wrap justify-between gap-2">
        <span className="text-muted">{label}</span>
        <span className={strong ? "font-bold text-ink" : "font-medium text-ink"}>
        {value ?? "-"}
      </span>
      </div>
  );
}
