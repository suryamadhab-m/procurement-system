
import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowLeft, Plus, Trash2 } from "lucide-react";

import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Button from "../components/ui/Button";

export default function PurchaseOrderNew() {
  const navigate = useNavigate();

  const [requisitions, setRequisitions] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [selectedRequisition, setSelectedRequisition] = useState("");
  const [supplierId, setSupplierId] = useState("");
  const [expectedDeliveryDate, setExpectedDeliveryDate] = useState("");
  const [paymentTerms, setPaymentTerms] = useState("");
  const [deliveryAddress, setDeliveryAddress] = useState("");
  const [items, setItems] = useState([]);

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  useEffect(() => {
    async function loadData() {
      try {
        const [requisitionRes, supplierRes] = await Promise.all([
          api.get("/requisitions", { params: { status: "APPROVED" } }),
          api.get("/suppliers", { params: { status: "ACTIVE" } }),
        ]);

        setRequisitions(unwrap(requisitionRes) || []);
        setSuppliers(unwrap(supplierRes) || []);
      } catch (err) {
        setError(errorMessage(err));
      } finally {
        setLoading(false);
      }
    }

    loadData();
  }, []);

  const handleRequisitionChange = (id) => {
    setSelectedRequisition(id);

    const requisition = requisitions.find(
        (r) => String(r.id) === id
    );

    if (!requisition) {
      setItems([]);
      return;
    }

    setItems(
        (requisition.items || []).map((item) => ({
          requisitionItemId: item.id,
          itemName: item.itemName,
          specification: item.specification,
          quantity: String(item.quantity ?? ""),
          unitPrice: String(item.estimatedUnitPrice ?? ""),
          taxPercent: "18",
        }))
    );
  };

  const updateItem = (index, field, value) => {
    setItems((current) =>
        current.map((item, i) =>
            i === index ? { ...item, [field]: value } : item
        )
    );
  };

  const removeItem = (index) => {
    setItems((current) => current.filter((_, i) => i !== index));
  };

  const subtotal = items.reduce(
      (sum, item) =>
          sum + Number(item.quantity || 0) * Number(item.unitPrice || 0),
      0
  );

  const taxTotal = items.reduce(
      (sum, item) => {
        const amount =
            Number(item.quantity || 0) * Number(item.unitPrice || 0);
        return sum + (amount * Number(item.taxPercent || 0)) / 100;
      },
      0
  );

  const grandTotal = subtotal + taxTotal;

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");
    setSuccess("");

    if (!selectedRequisition || !supplierId || !expectedDeliveryDate) {
      setError("Please select a requisition, supplier and delivery date.");
      return;
    }

    if (items.length === 0) {
      setError("At least one purchase order item is required.");
      return;
    }

    const invalidItem = items.some(
        (item) =>
            !item.quantity ||
            Number(item.quantity) <= 0 ||
            !item.unitPrice ||
            Number(item.unitPrice) <= 0 ||
            Number(item.taxPercent) < 0 ||
            Number(item.taxPercent) > 28
    );

    if (invalidItem) {
      setError("Check item quantities, prices and GST percentages.");
      return;
    }

    const payload = {
      requisitionId: Number(selectedRequisition),
      supplierId: Number(supplierId),
      expectedDeliveryDate,
      paymentTerms,
      deliveryAddress,
      items: items.map((item) => ({
        requisitionItemId: item.requisitionItemId,
        quantity: Number(item.quantity),
        unitPrice: Number(item.unitPrice),
        taxPercent: Number(item.taxPercent),
      })),
    };

    try {
      setSaving(true);

      const response = await api.post("/purchase-orders", payload);
      const created = unwrap(response);

      setSuccess("Purchase order created successfully!");

      if (created?.id) {
        setTimeout(() => navigate(`/purchase-orders/${created.id}`), 1000);
      } else {
        setTimeout(() => navigate("/purchase-orders"), 1000);
      }
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <p className="p-6 text-muted">Loading requisitions and suppliers...</p>;
  }

  return (
      <div className="space-y-6">
        <PageHeader
            title="Create Purchase Order"
            subtitle="Create a purchase order from an approved requisition"
            actions={
              <Button variant="secondary" onClick={() => navigate("/purchase-orders")}>
                <ArrowLeft size={16} />
                Back
              </Button>
            }
        />

        {error && (
            <div className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-700">
              {error}
            </div>
        )}

        {success && (
            <div className="rounded-xl border border-green-200 bg-green-50 p-3 text-sm text-green-700">
              {success}
            </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-6">
          <Card>
            <h2 className="mb-4 text-lg font-bold">Order Information</h2>

            <div className="grid gap-5 md:grid-cols-2">
              <div>
                <label className="mb-2 block text-sm font-semibold">
                  Approved Requisition *
                </label>
                <select
                    value={selectedRequisition}
                    onChange={(e) => handleRequisitionChange(e.target.value)}
                    required
                    className="w-full rounded-xl border border-line bg-white p-3 text-sm"
                >
                  <option value="">Select requisition</option>
                  {requisitions.map((r) => (
                      <option key={r.id} value={r.id}>
                        {r.prNumber} - {r.title}
                      </option>
                  ))}
                </select>
                {requisitions.length === 0 && (
                    <p className="mt-1 text-xs text-muted">
                      No approved requisitions available.
                    </p>
                )}
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold">
                  Active Supplier *
                </label>
                <select
                    value={supplierId}
                    onChange={(e) => setSupplierId(e.target.value)}
                    required
                    className="w-full rounded-xl border border-line bg-white p-3 text-sm"
                >
                  <option value="">Select supplier</option>
                  {suppliers.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.legalName}
                      </option>
                  ))}
                </select>
                {suppliers.length === 0 && (
                    <p className="mt-1 text-xs text-muted">
                      No active suppliers available.
                    </p>
                )}
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold">
                  Expected Delivery Date *
                </label>
                <input
                    type="date"
                    value={expectedDeliveryDate}
                    min={new Date().toLocaleDateString("en-CA")}
                    onChange={(e) => setExpectedDeliveryDate(e.target.value)}
                    required
                    className="w-full rounded-xl border border-line bg-white p-3 text-sm"
                />
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold">
                  Payment Terms
                </label>
                <input
                    type="text"
                    maxLength={50}
                    value={paymentTerms}
                    onChange={(e) => setPaymentTerms(e.target.value)}
                    placeholder="e.g. Net 30 days"
                    className="w-full rounded-xl border border-line p-3 text-sm"
                />
              </div>

              <div className="md:col-span-2">
                <label className="mb-2 block text-sm font-semibold">
                  Delivery Address
                </label>
                <textarea
                    maxLength={255}
                    value={deliveryAddress}
                    onChange={(e) => setDeliveryAddress(e.target.value)}
                    rows={3}
                    placeholder="Enter delivery address"
                    className="w-full rounded-xl border border-line p-3 text-sm"
                />
              </div>
            </div>
          </Card>

          <Card>
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-lg font-bold">Purchase Order Items</h2>
              <span className="text-sm text-muted">{items.length} items</span>
            </div>

            {items.length === 0 ? (
                <p className="py-6 text-center text-sm text-muted">
                  Select an approved requisition to load its items.
                </p>
            ) : (
                <div className="space-y-4">
                  {items.map((item, index) => (
                      <div
                          key={item.requisitionItemId}
                          className="rounded-xl border border-line p-4"
                      >
                        <div className="mb-3 flex items-start justify-between">
                          <div>
                            <h3 className="font-semibold">{item.itemName}</h3>
                            <p className="text-xs text-muted">
                              {item.specification || "No specification"}
                            </p>
                          </div>
                          <Button
                              type="button"
                              variant="danger"
                              onClick={() => removeItem(index)}
                              className="h-9 px-3"
                          >
                            <Trash2 size={15} />
                            Remove
                          </Button>
                        </div>

                        <div className="grid gap-3 sm:grid-cols-3">
                          <div>
                            <label className="mb-1 block text-xs font-semibold">
                              Quantity
                            </label>
                            <input
                                type="number"
                                min="0.01"
                                step="0.01"
                                value={item.quantity}
                                onChange={(e) =>
                                    updateItem(index, "quantity", e.target.value)
                                }
                                required
                                className="w-full rounded-lg border border-line p-2 text-sm"
                            />
                          </div>

                          <div>
                            <label className="mb-1 block text-xs font-semibold">
                              Unit Price
                            </label>
                            <input
                                type="number"
                                min="0.01"
                                step="0.01"
                                value={item.unitPrice}
                                onChange={(e) =>
                                    updateItem(index, "unitPrice", e.target.value)
                                }
                                required
                                className="w-full rounded-lg border border-line p-2 text-sm"
                            />
                          </div>

                          <div>
                            <label className="mb-1 block text-xs font-semibold">
                              GST %
                            </label>
                            <select
                                value={item.taxPercent}
                                onChange={(e) =>
                                    updateItem(index, "taxPercent", e.target.value)
                                }
                                className="w-full rounded-lg border border-line p-2 text-sm"
                            >
                              {[0, 5, 12, 18, 28].map((rate) => (
                                  <option key={rate} value={rate}>
                                    {rate}%
                                  </option>
                              ))}
                            </select>
                          </div>
                        </div>
                      </div>
                  ))}
                </div>
            )}
          </Card>

          <Card>
            <h2 className="mb-4 text-lg font-bold">Order Summary</h2>

            <div className="space-y-2 text-sm">
              <div className="flex justify-between">
                <span className="text-muted">Subtotal</span>
                <span>₹{subtotal.toFixed(2)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-muted">GST</span>
                <span>₹{taxTotal.toFixed(2)}</span>
              </div>
              <div className="flex justify-between border-t border-line pt-3 text-base font-bold">
                <span>Grand Total</span>
                <span>₹{grandTotal.toFixed(2)}</span>
              </div>
            </div>
          </Card>

          <div className="flex justify-end gap-3">
            <Button
                type="button"
                variant="secondary"
                onClick={() => navigate("/purchase-orders")}
            >
              Cancel
            </Button>
            <Button type="submit" loading={saving}>
              <Plus size={16} />
              Create Purchase Order
            </Button>
          </div>
        </form>
      </div>
  );
}
