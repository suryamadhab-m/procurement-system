
import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";

import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Button from "../components/ui/Button";
import { useToast } from "../components/ui/toastContext";

export default function PurchaseOrderNew() {
  const navigate = useNavigate();
  const toast = useToast();

  const [requisitions, setRequisitions] = useState([]);
  const [suppliers, setSuppliers] = useState([]);

  const [requisitionId, setRequisitionId] = useState("");
  const [supplierId, setSupplierId] = useState("");
  const [expectedDeliveryDate, setExpectedDeliveryDate] = useState("");
  const [paymentTerms, setPaymentTerms] = useState("");
  const [deliveryAddress, setDeliveryAddress] = useState("");

  const [itemPrices, setItemPrices] = useState({});
  const [itemTaxes, setItemTaxes] = useState({});

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    const loadData = async () => {
      try {
        const [requisitionResponse, supplierResponse] = await Promise.all([
          api.get("/requisitions", {
            params: { status: "APPROVED" },
          }),
          api.get("/suppliers", {
            params: { status: "ACTIVE" },
          }),
        ]);

        const requisitionData = unwrap(requisitionResponse);
        const supplierData = unwrap(supplierResponse);

        setRequisitions(
            Array.isArray(requisitionData) ? requisitionData : []
        );

        setSuppliers(
            Array.isArray(supplierData) ? supplierData : []
        );
      } catch (error) {
        toast(errorMessage(error), "error");
      } finally {
        setLoading(false);
      }
    };

    loadData();
  }, [toast]);

  const selectedRequisition = requisitions.find(
      (item) => String(item.id) === requisitionId
  );

  const items = selectedRequisition?.items || [];

  const totals = useMemo(() => {
    let subTotal = 0;
    let taxTotal = 0;

    items.forEach((item) => {
      const quantity = Number(item.quantity || 0);
      const unitPrice = Number(itemPrices[item.id] || 0);
      const taxPercent = Number(itemTaxes[item.id] ?? 18);

      const lineTotal = quantity * unitPrice;

      subTotal += lineTotal;
      taxTotal += (lineTotal * taxPercent) / 100;
    });

    return {
      subTotal,
      taxTotal,
      grandTotal: subTotal + taxTotal,
    };
  }, [items, itemPrices, itemTaxes]);

  const updatePrice = (itemId, value) => {
    setItemPrices((previous) => ({
      ...previous,
      [itemId]: value,
    }));
  };

  const updateTax = (itemId, value) => {
    setItemTaxes((previous) => ({
      ...previous,
      [itemId]: value,
    }));
  };

  const handleCreate = async (event) => {
    event.preventDefault();

    if (!requisitionId || !supplierId) {
      toast("Please select a requisition and supplier.", "error");
      return;
    }

    if (!expectedDeliveryDate) {
      toast("Please select an expected delivery date.", "error");
      return;
    }

    if (!items.length) {
      toast("The selected requisition has no items.", "error");
      return;
    }

    const invalidItem = items.some((item) => {
      const price = Number(itemPrices[item.id]);
      const tax = Number(itemTaxes[item.id] ?? 18);

      return (
          !Number.isFinite(price) ||
          price <= 0 ||
          !Number.isFinite(tax) ||
          tax < 0 ||
          tax > 28
      );
    });

    if (invalidItem) {
      toast("Enter a valid unit price and GST for every item.", "error");
      return;
    }

    const payload = {
      requisitionId: Number(requisitionId),
      supplierId: Number(supplierId),
      expectedDeliveryDate,
      paymentTerms,
      deliveryAddress,
      items: items.map((item) => ({
        requisitionItemId: item.id,
        quantity: Number(item.quantity),
        unitPrice: Number(itemPrices[item.id]),
        taxPercent: Number(itemTaxes[item.id] ?? 18),
      })),
    };

    try {
      setSaving(true);

      const response = await api.post("/purchase-orders", payload);
      const createdOrder = unwrap(response);

      toast("Purchase order created successfully.");

      if (createdOrder?.id) {
        navigate(`/purchase-orders/${createdOrder.id}`);
      } else {
        navigate("/purchase-orders");
      }
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <p className="p-6 text-sm text-slate-500">Loading...</p>;
  }

  return (
      <div className="space-y-6">
        <PageHeader
            title="New purchase order"
            subtitle="Create a PO from an approved requisition"
        />

        <form onSubmit={handleCreate} className="space-y-6">
          <Card>
            <div className="space-y-5 p-5">
              <h2 className="text-lg font-semibold">Purchase order details</h2>

              <div>
                <label className="mb-2 block text-sm font-medium">
                  Approved requisition
                </label>

                <select
                    value={requisitionId}
                    onChange={(event) => {
                      setRequisitionId(event.target.value);
                      setItemPrices({});
                      setItemTaxes({});
                    }}
                    required
                    className="w-full rounded-lg border border-slate-300 p-3"
                >
                  <option value="">Select requisition</option>
                  {requisitions.map((requisition) => (
                      <option key={requisition.id} value={requisition.id}>
                        {requisition.prNumber} - {requisition.title}
                      </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-2 block text-sm font-medium">
                  Active supplier
                </label>

                <select
                    value={supplierId}
                    onChange={(event) => setSupplierId(event.target.value)}
                    required
                    className="w-full rounded-lg border border-slate-300 p-3"
                >
                  <option value="">Select supplier</option>
                  {suppliers.map((supplier) => (
                      <option key={supplier.id} value={supplier.id}>
                        {supplier.legalName}
                      </option>
                  ))}
                </select>
              </div>

              <div className="grid gap-4 md:grid-cols-2">
                <div>
                  <label className="mb-2 block text-sm font-medium">
                    Expected delivery date
                  </label>
                  <input
                      type="date"
                      min={new Date().toISOString().split("T")[0]}
                      value={expectedDeliveryDate}
                      onChange={(event) =>
                          setExpectedDeliveryDate(event.target.value)
                      }
                      required
                      className="w-full rounded-lg border border-slate-300 p-3"
                  />
                </div>

                <div>
                  <label className="mb-2 block text-sm font-medium">
                    Payment terms
                  </label>
                  <input
                      type="text"
                      maxLength={50}
                      value={paymentTerms}
                      onChange={(event) => setPaymentTerms(event.target.value)}
                      placeholder="Example: Net 30"
                      className="w-full rounded-lg border border-slate-300 p-3"
                  />
                </div>
              </div>

              <div>
                <label className="mb-2 block text-sm font-medium">
                  Delivery address
                </label>
                <input
                    type="text"
                    maxLength={255}
                    value={deliveryAddress}
                    onChange={(event) => setDeliveryAddress(event.target.value)}
                    placeholder="Enter delivery address"
                    className="w-full rounded-lg border border-slate-300 p-3"
                />
              </div>
            </div>
          </Card>

          <Card>
            <div className="space-y-4 p-5">
              <h2 className="text-lg font-semibold">Requisition items</h2>

              {!selectedRequisition ? (
                  <p className="text-sm text-slate-500">
                    Select an approved requisition to load its items.
                  </p>
              ) : items.length === 0 ? (
                  <p className="text-sm text-slate-500">
                    No items found in this requisition.
                  </p>
              ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead>
                      <tr className="border-b text-slate-500">
                        <th className="p-3">Item</th>
                        <th className="p-3">Quantity</th>
                        <th className="p-3">Unit price (₹)</th>
                        <th className="p-3">GST (%)</th>
                      </tr>
                      </thead>

                      <tbody>
                      {items.map((item) => (
                          <tr key={item.id} className="border-b">
                            <td className="p-3">
                              <div className="font-medium">{item.itemName}</div>
                              {item.specification && (
                                  <div className="text-xs text-slate-500">
                                    {item.specification}
                                  </div>
                              )}
                            </td>

                            <td className="p-3">
                              {item.quantity} {item.unit || ""}
                            </td>

                            <td className="p-3">
                              <input
                                  type="number"
                                  min="0.01"
                                  step="0.01"
                                  value={itemPrices[item.id] ?? ""}
                                  onChange={(event) =>
                                      updatePrice(item.id, event.target.value)
                                  }
                                  required
                                  placeholder="0.00"
                                  className="w-28 rounded-lg border border-slate-300 p-2"
                              />
                            </td>

                            <td className="p-3">
                              <input
                                  type="number"
                                  min="0"
                                  max="28"
                                  step="0.01"
                                  value={itemTaxes[item.id] ?? "18"}
                                  onChange={(event) =>
                                      updateTax(item.id, event.target.value)
                                  }
                                  className="w-24 rounded-lg border border-slate-300 p-2"
                              />
                            </td>
                          </tr>
                      ))}
                      </tbody>
                    </table>
                  </div>
              )}
            </div>
          </Card>

          <Card>
            <div className="space-y-3 p-5">
              <h2 className="text-lg font-semibold">Order summary</h2>

              <div className="flex justify-between text-sm">
                <span>Subtotal</span>
                <span>₹{totals.subTotal.toFixed(2)}</span>
              </div>

              <div className="flex justify-between text-sm">
                <span>GST</span>
                <span>₹{totals.taxTotal.toFixed(2)}</span>
              </div>

              <div className="flex justify-between border-t pt-3 font-semibold">
                <span>Grand total</span>
                <span>₹{totals.grandTotal.toFixed(2)}</span>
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

            <Button type="submit" disabled={saving || !items.length}>
              {saving ? "Creating..." : "Create purchase order"}
            </Button>
          </div>
        </form>
      </div>
  );
}
