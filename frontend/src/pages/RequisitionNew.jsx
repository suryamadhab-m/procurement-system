
import { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import { Plus, Save, Send, Trash2 } from "lucide-react";
import api, { errorMessage } from "../api/client";
import {
  createRequisition,
  submitRequisition,
} from "../api/requisitions";
import { useToast } from "../components/ui/toastContext";
import { formatINR } from "../lib/format";
import PageHeader from "../components/ui/PageHeader";
import Button from "../components/ui/Button";
import Card from "../components/ui/Card";

const PRIORITIES = [
  { value: "LOW", label: "Low" },
  { value: "MEDIUM", label: "Medium" },
  { value: "HIGH", label: "High" },
];

const UNITS = ["NOS", "KG", "MTR", "LTR", "BOX", "PCS", "SET"];

export default function RequisitionNew() {
  const navigate = useNavigate();
  const showToast = useToast();

  // Master data
  const [departments, setDepartments] = useState([]);
  const [categories, setCategories] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [loadingMaster, setLoadingMaster] = useState(true);

  // Catalog item suggestions
  const [catalogItems, setCatalogItems] = useState([]);
  const [loadingCatalogItems, setLoadingCatalogItems] = useState(false);

  // Form state
  const [form, setForm] = useState({
    title: "",
    justification: "",
    departmentId: "",
    categoryId: "",
    priority: "MEDIUM",
    neededBy: "",
  });

  // Items state
  const [items, setItems] = useState([
    {
      itemName: "",
      specification: "",
      quantity: "",
      unit: "NOS",
      estimatedUnitPrice: "",
      preferredSupplierId: "",
    },
  ]);

  // Submitting state
  const [submitting, setSubmitting] = useState(false);
  const [submitMode, setSubmitMode] = useState(null);

  // Extract arrays from direct or wrapped API responses
  const extractList = (response) => {
    const data =
      response?.data?.data ??
      response?.data ??
      response;

    return Array.isArray(data) ? data : [];
  };

  // Load master data independently
  useEffect(() => {
    let active = true;

    const loadMasterData = async () => {
      try {
        const results = await Promise.allSettled([
          api.get("/master/departments"),
          api.get("/master/categories"),
          api.get("/master/suppliers?status=ACTIVE"),
        ]);

        if (!active) return;

        // Departments
        if (results[0].status === "fulfilled") {
          setDepartments(extractList(results[0].value));
        } else {
          console.error(
            "Department loading failed:",
            results[0].reason
          );
          setDepartments([]);
        }

        // Categories
        if (results[1].status === "fulfilled") {
          setCategories(extractList(results[1].value));
        } else {
          console.error(
            "Category loading failed:",
            results[1].reason
          );
          setCategories([]);
        }

        // Suppliers
        if (results[2].status === "fulfilled") {
          setSuppliers(extractList(results[2].value));
        } else {
          console.error(
            "Supplier loading failed:",
            results[2].reason
          );
          setSuppliers([]);
        }

        if (
          results[0].status === "rejected" ||
          results[1].status === "rejected"
        ) {
          showToast(
            "Departments or categories could not be loaded.",
            "error"
          );
        }
      } catch (err) {
        console.error("Master data loading error:", err);

        if (active) {
          showToast(errorMessage(err), "error");
        }
      } finally {
        if (active) {
          setLoadingMaster(false);
        }
      }
    };

    loadMasterData();

    return () => {
      active = false;
    };
  }, [showToast]);

  // Load catalog item suggestions whenever category changes
  useEffect(() => {
    let active = true;

    const loadCatalogItems = async () => {
      if (!form.categoryId) {
        setCatalogItems([]);
        setLoadingCatalogItems(false);
        return;
      }

      setLoadingCatalogItems(true);

      try {
        const response = await api.get("/catalog/items", {
          params: {
            categoryId: form.categoryId,
          },
        });

        if (!active) return;

        const list = extractList(response);

        // Support string arrays and object-based responses
        const names = list
          .map((item) => {
            if (typeof item === "string") {
              return item;
            }

            return item.itemName ?? item.name ?? "";
          })
          .filter(Boolean);

        setCatalogItems([...new Set(names)]);
      } catch (err) {
        console.error(
          "Catalog item suggestions failed:",
          err
        );

        if (active) {
          setCatalogItems([]);
        }
      } finally {
        if (active) {
          setLoadingCatalogItems(false);
        }
      }
    };

    loadCatalogItems();

    return () => {
      active = false;
    };
  }, [form.categoryId]);

  // Minimum date
  const today = new Date().toISOString().split("T")[0];

  // Live total calculation
  const totalAmount = items.reduce((sum, item) => {
    const qty = Number(item.quantity) || 0;
    const price = Number(item.estimatedUnitPrice) || 0;

    return sum + qty * price;
  }, 0);

  // Form handlers
  const handleFormChange = (e) => {
    const { name, value } = e.target;

    setForm((prev) => ({
      ...prev,
      [name]: value,
    }));
  };

  const handleItemChange = (index, field, value) => {
    setItems((prev) =>
      prev.map((item, i) =>
        i === index
          ? { ...item, [field]: value }
          : item
      )
    );
  };

  // Add item
  const addItem = () => {
    setItems((prev) => [
      ...prev,
      {
        itemName: "",
        specification: "",
        quantity: "",
        unit: "NOS",
        estimatedUnitPrice: "",
        preferredSupplierId: "",
      },
    ]);
  };

  // Remove item
  const removeItem = (index) => {
    if (items.length === 1) return;

    setItems((prev) =>
      prev.filter((_, i) => i !== index)
    );
  };

  // Form validation
  const validateForm = () => {
    if (!form.title.trim()) {
      return "Title is required";
    }

    if (!form.justification.trim()) {
      return "Justification is required";
    }

    if (!form.departmentId) {
      return "Department is required";
    }

    if (!form.categoryId) {
      return "Category is required";
    }

    if (!form.neededBy) {
      return "Needed-by date is required";
    }

    if (items.length === 0) {
      return "At least one requisition item is required";
    }

    for (let i = 0; i < items.length; i++) {
      const item = items[i];

      if (!item.itemName.trim()) {
        return `Item ${i + 1}: Item name is required`;
      }

      if (
        !Number.isInteger(Number(item.quantity)) ||
        Number(item.quantity) <= 0
      ) {
        return `Item ${i + 1}: Quantity must be a positive whole number`;
      }

      if (!item.unit) {
        return `Item ${i + 1}: Unit is required`;
      }

      if (
        !Number.isFinite(Number(item.estimatedUnitPrice)) ||
        Number(item.estimatedUnitPrice) <= 0
      ) {
        return `Item ${i + 1}: Estimated unit price must be greater than 0`;
      }
    }

    return null;
  };

  // Build API payload
  const buildPayload = () => ({
    title: form.title.trim(),
    justification: form.justification.trim(),
    departmentId: Number(form.departmentId),
    categoryId: Number(form.categoryId),
    priority: form.priority,
    neededBy: form.neededBy,

    items: items.map((item) => ({
      itemName: item.itemName.trim(),
      specification: item.specification.trim(),
      quantity: Number(item.quantity),
      unit: item.unit,
      estimatedUnitPrice: Number(item.estimatedUnitPrice),

      preferredSupplierId: item.preferredSupplierId
        ? Number(item.preferredSupplierId)
        : null,
    })),
  });

  // Save draft
  const handleSaveDraft = async () => {
    const err = validateForm();

    if (err) {
      showToast(err, "error");
      return;
    }

    setSubmitting(true);
    setSubmitMode("draft");

    try {
      const data = buildPayload();

      const created = await createRequisition(data);

      showToast("Draft saved successfully");

      navigate(`/requisitions/${created.id}`);
    } catch (err) {
      console.error("Save draft failed:", err);
      showToast(errorMessage(err), "error");
    } finally {
      setSubmitting(false);
      setSubmitMode(null);
    }
  };

  // Submit requisition for approval
  const handleSubmit = async () => {
    const err = validateForm();

    if (err) {
      showToast(err, "error");
      return;
    }

    setSubmitting(true);
    setSubmitMode("submit");

    try {
      const data = buildPayload();

      // Step 1: Create draft
      const created = await createRequisition(data);

      // Step 2: Submit draft for approval
      const submitted = await submitRequisition(created.id);

      showToast("Requisition submitted for approval");

      navigate(`/requisitions/${submitted.id}`);
    } catch (err) {
      console.error("Requisition submission failed:", err);
      showToast(errorMessage(err), "error");
    } finally {
      setSubmitting(false);
      setSubmitMode(null);
    }
  };

  // Cancel
  const handleCancel = () => {
    navigate("/requisitions");
  };

  // Loading screen
  if (loadingMaster) {
    return (
      <div className="space-y-6 p-6">
        <PageHeader
          title="New Requisition"
          subtitle="Items, quantities and estimated prices"
        />

        <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-3">
          {[1, 2, 3].map((i) => (
            <Card key={i}>
              <div className="h-64 animate-pulse rounded-lg bg-line-soft" />
            </Card>
          ))}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6 p-6">
      <PageHeader
        title="New Requisition"
        subtitle="Items, quantities and estimated prices"
        actions={
          <Button
            variant="secondary"
            onClick={handleCancel}
          >
            Cancel
          </Button>
        }
      />

      {/* Main form card */}
      <Card className="space-y-6">
        <div className="grid gap-4 md:grid-cols-2">
          {/* Title */}
          <div>
            <label className="block text-sm font-medium text-text mb-1">
              Title *
            </label>

            <input
              name="title"
              value={form.title}
              onChange={handleFormChange}
              placeholder="e.g. Laptops for new hires"
              className="w-full h-11 rounded-xl border border-line bg-white px-4 text-sm outline-none focus:border-amber"
              required
            />
          </div>

          {/* Department */}
          <div>
            <label className="block text-sm font-medium text-text mb-1">
              Department *
            </label>

            <select
              name="departmentId"
              value={form.departmentId}
              onChange={handleFormChange}
              className="w-full h-11 rounded-xl border border-line bg-white px-4 text-sm outline-none focus:border-amber"
              required
            >
              <option value="">Select department</option>

              {departments.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.name}
                </option>
              ))}
            </select>
          </div>

          {/* Category */}
          <div>
            <label className="block text-sm font-medium text-text mb-1">
              Category *
            </label>

            <select
              name="categoryId"
              value={form.categoryId}
              onChange={handleFormChange}
              className="w-full h-11 rounded-xl border border-line bg-white px-4 text-sm outline-none focus:border-amber"
              required
            >
              <option value="">Select category</option>

              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </div>

          {/* Priority */}
          <div>
            <label className="block text-sm font-medium text-text mb-1">
              Priority *
            </label>

            <select
              name="priority"
              value={form.priority}
              onChange={handleFormChange}
              className="w-full h-11 rounded-xl border border-line bg-white px-4 text-sm outline-none focus:border-amber"
              required
            >
              {PRIORITIES.map((p) => (
                <option key={p.value} value={p.value}>
                  {p.label}
                </option>
              ))}
            </select>
          </div>

          {/* Needed by */}
          <div>
            <label className="block text-sm font-medium text-text mb-1">
              Needed by *
            </label>

            <input
              name="neededBy"
              type="date"
              min={today}
              value={form.neededBy}
              onChange={handleFormChange}
              className="w-full h-11 rounded-xl border border-line bg-white px-4 text-sm outline-none focus:border-amber"
              required
            />
          </div>
        </div>

        {/* Justification */}
        <div>
          <label className="block text-sm font-medium text-text mb-1">
            Justification *
          </label>

          <textarea
            name="justification"
            value={form.justification}
            onChange={handleFormChange}
            rows={3}
            placeholder="Business justification for this purchase..."
            className="w-full rounded-xl border border-line bg-white px-4 py-3 text-sm outline-none focus:border-amber resize-none"
            required
          />
        </div>
      </Card>

      {/* Items table */}
      <Card className="space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="m-0 font-display text-lg font-bold text-ink">
            Items
          </h3>

          <Button
            variant="secondary"
            icon={Plus}
            size="sm"
            onClick={addItem}
          >
            Add Item
          </Button>
        </div>

        {loadingCatalogItems && (
          <p className="text-xs text-muted">
            Loading catalog item suggestions...
          </p>
        )}

        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="text-left text-xs text-muted border-b border-line-soft">
                <th className="px-2 py-2 w-48">Item name *</th>
                <th className="px-2 py-2">Specification</th>
                <th className="px-2 py-2">Qty *</th>
                <th className="px-2 py-2">Unit *</th>
                <th className="px-2 py-2">Est. unit price (₹) *</th>
                <th className="px-2 py-2">Preferred supplier</th>
                <th className="px-2 py-2">Line total</th>
                <th className="px-2 py-2"></th>
              </tr>
            </thead>

            <tbody>
              {items.map((item, index) => (
                <tr
                  key={index}
                  className="border-b border-line-soft last:border-0"
                >
                  {/* Item name with catalog suggestions */}
                  <td className="px-2 py-2">
                    <input
                      value={item.itemName}
                      list={`catalog-item-suggestions-${index}`}
                      onChange={(e) =>
                        handleItemChange(
                          index,
                          "itemName",
                          e.target.value
                        )
                      }
                      placeholder="Search or enter item name"
                      className="w-full h-10 rounded-xl border border-line bg-white px-3 text-sm outline-none focus:border-amber"
                      required
                    />

                    <datalist id={`catalog-item-suggestions-${index}`}>
                      {catalogItems.map((name) => (
                        <option key={name} value={name} />
                      ))}
                    </datalist>
                  </td>

                  {/* Specification */}
                  <td className="px-2 py-2">
                    <input
                      value={item.specification}
                      onChange={(e) =>
                        handleItemChange(
                          index,
                          "specification",
                          e.target.value
                        )
                      }
                      placeholder="Specification (optional)"
                      className="w-full h-10 rounded-xl border border-line bg-white px-3 text-sm outline-none focus:border-amber"
                    />
                  </td>

                  {/* Quantity: whole numbers only */}
                  <td className="px-2 py-2">
                    <input
                      type="number"
                      step="1"
                      min="1"
                      value={item.quantity}
                      onChange={(e) =>
                        handleItemChange(
                          index,
                          "quantity",
                          e.target.value
                        )
                      }
                      placeholder="Qty"
                      className="w-full h-10 rounded-xl border border-line bg-white px-3 text-sm outline-none focus:border-amber text-right"
                      required
                    />
                  </td>

                  {/* Unit */}
                  <td className="px-2 py-2">
                    <select
                      value={item.unit}
                      onChange={(e) =>
                        handleItemChange(
                          index,
                          "unit",
                          e.target.value
                        )
                      }
                      className="w-full h-10 rounded-xl border border-line bg-white px-3 text-sm outline-none focus:border-amber"
                      required
                    >
                      {UNITS.map((u) => (
                        <option key={u} value={u}>
                          {u}
                        </option>
                      ))}
                    </select>
                  </td>

                  {/* Estimated price */}
                  <td className="px-2 py-2">
                    <input
                      type="number"
                      step="0.01"
                      min="0.01"
                      value={item.estimatedUnitPrice}
                      onChange={(e) =>
                        handleItemChange(
                          index,
                          "estimatedUnitPrice",
                          e.target.value
                        )
                      }
                      placeholder="Price"
                      className="w-full h-10 rounded-xl border border-line bg-white px-3 text-sm outline-none focus:border-amber text-right"
                      required
                    />
                  </td>

                  {/* Preferred supplier */}
                  <td className="px-2 py-2">
                    <select
                      value={item.preferredSupplierId}
                      onChange={(e) =>
                        handleItemChange(
                          index,
                          "preferredSupplierId",
                          e.target.value
                        )
                      }
                      className="w-full h-10 rounded-xl border border-line bg-white px-3 text-sm outline-none focus:border-amber"
                    >
                      <option value="">None</option>

                      {suppliers.map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.name}
                        </option>
                      ))}
                    </select>
                  </td>

                  {/* Line total */}
                  <td className="px-2 py-2 text-right font-semibold tabular-nums">
                    {formatINR(
                      (Number(item.quantity) || 0) *
                        (Number(item.estimatedUnitPrice) || 0),
                      0
                    )}
                  </td>

                  {/* Remove item */}
                  <td className="px-2 py-2 text-center">
                    <button
                      type="button"
                      onClick={() => removeItem(index)}
                      disabled={items.length === 1}
                      className="h-10 w-10 cursor-pointer items-center justify-center rounded-lg text-muted hover:bg-danger/10 hover:text-danger disabled:opacity-30 disabled:cursor-not-allowed"
                      aria-label="Remove item"
                    >
                      <Trash2 size={16} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        {/* Total */}
        <div className="flex items-center justify-end gap-4 pt-2 border-t border-line-soft">
          <div className="text-right">
            <div className="text-xs text-muted">
              Total
            </div>

            <div className="font-display text-2xl font-bold text-ink tabular">
              {formatINR(totalAmount, 0)}
            </div>
          </div>
        </div>
      </Card>

      {/* Action buttons */}
      <div className="flex flex-wrap justify-end gap-3">
        <Button
          variant="secondary"
          onClick={handleCancel}
          disabled={submitting}
        >
          Cancel
        </Button>

        <Button
          variant="secondary"
          icon={Save}
          onClick={handleSaveDraft}
          disabled={submitting}
          loading={submitting && submitMode === "draft"}
        >
          Save Draft
        </Button>

        <Button
          icon={Send}
          onClick={handleSubmit}
          disabled={submitting}
          loading={submitting && submitMode === "submit"}
        >
          Submit for Approval
        </Button>
      </div>
    </div>
  );
}
