
import { useCallback, useEffect, useMemo, useState } from "react";
import { Search, Plus, Star, X, CheckCircle, Ban, Pause, KeyRound } from "lucide-react";

import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Button from "../components/ui/Button";
import StatusBadge from "../components/ui/StatusBadge";
import { useToast } from "../components/ui/toastContext";
import { useCurrentUser } from "../components/layout/userContext";
import ExitRequestsPanel from "../components/suppliers/ExitRequestsPanel";
import Dialog from "../components/ui/Dialog";
import ScorecardView from "../components/supplier/ScorecardView";
import Skeleton from "../components/ui/Skeleton";

const emptyForm = {
  legalName: "",
  contactPerson: "",
  email: "",
  phone: "",
  gstNumber: "",
  panNumber: "",
  addressLine: "",
  city: "",
  state: "",
  paymentTerms: "",
  categoryIds: [],
};

const emptyCatalogForm = {
  supplierId: "",
  categoryId: "",
  itemName: "",
  unit: "",
  unitPrice: "",
  availableQty: "",
  leadTimeDays: "",
};

export default function Suppliers() {
  const toast = useToast();
  const me = useCurrentUser();
  const isAdmin = Boolean(me?.roles?.includes("ADMIN"));

  const [suppliers, setSuppliers] = useState([]);
  const [categories, setCategories] = useState([]);

  const [catalogItems, setCatalogItems] = useState([]);
  const [catalogLoading, setCatalogLoading] = useState(false);
  const [showCatalogForm, setShowCatalogForm] = useState(false);
  const [editingCatalogItem, setEditingCatalogItem] = useState(null);

  const [catalogForm, setCatalogForm] = useState(emptyCatalogForm);
  const [catalogSaving, setCatalogSaving] = useState(false);

  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);

  const [showRegister, setShowRegister] = useState(false);
  const [form, setForm] = useState(emptyForm);

  const [selectedSupplier, setSelectedSupplier] = useState(null);
  const [actionStatus, setActionStatus] = useState("");
  const [remarks, setRemarks] = useState("");

  const [activeTab, setActiveTab] = useState("suppliers");

  // Scorecard dialog: opened by clicking a supplier's name
  const [scorecardFor, setScorecardFor] = useState(null);
  const [scorecard, setScorecard] = useState(null);

  const openScorecard = async (supplier) => {
    setScorecardFor(supplier);
    setScorecard(null);
    try {
      setScorecard(unwrap(await api.get(`/suppliers/${supplier.id}/scorecard`)));
    } catch (error) {
      toast(errorMessage(error), "error");
      setScorecardFor(null);
    }
  };

  const loadData = useCallback(async () => {
    setLoading(true);

    try {
      const [supplierRes, categoryRes] = await Promise.all([
        api.get("/suppliers"),
        api.get("/categories"),
      ]);

      setSuppliers(unwrap(supplierRes) || []);
      setCategories(unwrap(categoryRes) || []);
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }, [toast]);

  const loadCatalog = useCallback(async () => {
    setCatalogLoading(true);

    try {
      const response = await api.get("/catalog");
      setCatalogItems(unwrap(response) || []);
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setCatalogLoading(false);
    }
  }, [toast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  useEffect(() => {
    if (activeTab === "catalog") {
      loadCatalog();
    }
  }, [activeTab, loadCatalog]);

  const filteredSuppliers = useMemo(() => {
    const term = search.trim().toLowerCase();

    if (!term) return suppliers;

    return suppliers.filter((supplier) =>
        [
          supplier.supplierCode,
          supplier.legalName,
          supplier.gstNumber,
          supplier.email,
          supplier.contactPerson,
        ].some((value) => value?.toLowerCase().includes(term))
    );
  }, [suppliers, search]);

  const updateField = (field, value) => {
    setForm((previous) => ({ ...previous, [field]: value }));
  };

  const updateCatalogField = (field, value) => {
    setCatalogForm((previous) => ({
      ...previous,
      [field]: value,
    }));
  };

  const openNewCatalogForm = () => {
    setEditingCatalogItem(null);
    setCatalogForm(emptyCatalogForm);
    setShowCatalogForm(true);
  };

  const openEditCatalogForm = (item) => {
    setEditingCatalogItem(item);

    setCatalogForm({
      supplierId: String(item.supplierId || ""),
      categoryId: String(item.categoryId || ""),
      itemName: item.itemName || "",
      unit: item.unit || "",
      unitPrice: String(item.unitPrice ?? ""),
      availableQty: String(item.availableQty ?? ""),
      leadTimeDays: String(item.leadTimeDays ?? ""),
    });

    setShowCatalogForm(true);
  };

  const saveCatalogItem = async (event) => {
    event.preventDefault();

    setCatalogSaving(true);

    const payload = {
      ...catalogForm,
      supplierId: Number(catalogForm.supplierId),
      categoryId: Number(catalogForm.categoryId),
      unitPrice: Number(catalogForm.unitPrice),
      availableQty: Number(catalogForm.availableQty),
      leadTimeDays: Number(catalogForm.leadTimeDays),
    };

    try {
      if (editingCatalogItem) {
        await api.put(`/catalog/${editingCatalogItem.id}`, payload);
        toast("Catalog item updated successfully.");
      } else {
        await api.post("/catalog", payload);
        toast("Catalog item added successfully.");
      }

      setShowCatalogForm(false);
      setEditingCatalogItem(null);
      setCatalogForm(emptyCatalogForm);
      await loadCatalog();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setCatalogSaving(false);
    }
  };

  const toggleCategory = (categoryId) => {
    setForm((previous) => ({
      ...previous,
      categoryIds: previous.categoryIds.includes(categoryId)
          ? previous.categoryIds.filter((id) => id !== categoryId)
          : [...previous.categoryIds, categoryId],
    }));
  };

  const registerSupplier = async (event) => {
    event.preventDefault();

    if (form.categoryIds.length === 0) {
      toast("Please select at least one category.", "error");
      return;
    }

    setSaving(true);

    try {
      await api.post("/suppliers", form);
      toast("Supplier registered successfully.");
      setShowRegister(false);
      setForm(emptyForm);
      await loadData();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  const openStatusAction = (supplier, status) => {
    setSelectedSupplier(supplier);
    setActionStatus(status);
    setRemarks("");
  };

  const updateSupplierStatus = async (event) => {
    event.preventDefault();

    if (
        ["SUSPENDED", "BLACKLISTED"].includes(actionStatus) &&
        !remarks.trim()
    ) {
      toast("Remarks are required for this action.", "error");
      return;
    }

    setSaving(true);

    try {
      const response = await api.patch(`/suppliers/${selectedSupplier.id}/status`, {
        status: actionStatus,
        remarks: remarks.trim(),
      });
      const updated = unwrap(response);

      // Approving also gives the supplier its portal login; the server says what happened to it.
      toast(
          updated?.portalLoginMessage
              ? `Supplier is now ${actionStatus}. ${updated.portalLoginMessage}`
              : `Supplier status updated to ${actionStatus}.`
      );
      setSelectedSupplier(null);
      setActionStatus("");
      setRemarks("");
      await loadData();
    } catch (error) {
      toast(errorMessage(error), "error");
    } finally {
      setSaving(false);
    }
  };

  // Procurement registers, suspends and blacklists. Only Admin approves (makes a supplier ACTIVE) or rejects a new one.
  const renderActions = (supplier) => {
    if (supplier.status === "PENDING_VERIFICATION") {
      if (!isAdmin) {
        return <span className="text-sm text-muted">Waiting for admin approval</span>;
      }
      return (
          <div className="flex flex-wrap gap-2">
            <Button icon={CheckCircle} onClick={() => openStatusAction(supplier, "ACTIVE")}>
              Approve
            </Button>
            <Button variant="danger" icon={Ban} onClick={() => openStatusAction(supplier, "BLACKLISTED")}>
              Reject
            </Button>
          </div>
      );
    }

    if (supplier.status === "ACTIVE") {
      return (
          <div className="flex flex-wrap gap-2">
            <Button
                variant="secondary"
                icon={Pause}
                onClick={() => openStatusAction(supplier, "SUSPENDED")}
            >
              Suspend
            </Button>
            <Button
                variant="danger"
                icon={Ban}
                onClick={() => openStatusAction(supplier, "BLACKLISTED")}
            >
              Blacklist
            </Button>
          </div>
      );
    }

    if (supplier.status === "SUSPENDED") {
      return (
          <div className="flex flex-wrap gap-2">
            {isAdmin && (
                <Button icon={CheckCircle} onClick={() => openStatusAction(supplier, "ACTIVE")}>
                  Reactivate
                </Button>
            )}
            <Button
                variant="danger"
                icon={Ban}
                onClick={() => openStatusAction(supplier, "BLACKLISTED")}
            >
              Blacklist
            </Button>
          </div>
      );
    }

    if (supplier.status === "INACTIVE") {
      return isAdmin ? (
          <Button variant="secondary" icon={CheckCircle} onClick={() => openStatusAction(supplier, "ACTIVE")}>
            Re-onboard
          </Button>
      ) : (
          <span className="text-sm text-muted">Partnership ended</span>
      );
    }

    return <span className="text-sm text-muted">No actions</span>;
  };

  const actionTitle = () => {
    if (!selectedSupplier) return "";
    if (actionStatus === "ACTIVE") {
      if (selectedSupplier.status === "PENDING_VERIFICATION") return "Approve Supplier";
      if (selectedSupplier.status === "INACTIVE") return "Re-onboard Supplier";
      return "Reactivate Supplier";
    }
    if (actionStatus === "SUSPENDED") return "Suspend Supplier";
    return selectedSupplier.status === "PENDING_VERIFICATION" ? "Reject Supplier" : "Blacklist Supplier";
  };

  const renderRating = (rating) => {
    const value = Number(rating || 0);

    return (
        <span className="inline-flex items-center gap-1 text-sm">
        <Star size={15} className="fill-amber text-amber" />
          {value > 0 ? value.toFixed(1) : "Not rated"}
      </span>
    );
  };

  return (
      <div className="space-y-6">
        <PageHeader
            title="Suppliers"
            subtitle="Registered suppliers, status and ratings"
            actions={
              <Button icon={Plus} onClick={() => setShowRegister(true)}>
                Register Supplier
              </Button>
            }
        />

        <div className="flex gap-3 border-b border-line">
          <button
              type="button"
              onClick={() => setActiveTab("suppliers")}
              className={`px-4 py-3 text-sm font-semibold ${
                  activeTab === "suppliers"
                      ? "border-b-2 border-ink text-ink"
                      : "text-muted"
              }`}
          >
            Suppliers
          </button>

          <button
              type="button"
              onClick={() => setActiveTab("catalog")}
              className={`px-4 py-3 text-sm font-semibold ${
                  activeTab === "catalog"
                      ? "border-b-2 border-ink text-ink"
                      : "text-muted"
              }`}
          >
            Catalog
          </button>

          <button
              type="button"
              onClick={() => setActiveTab("exits")}
              className={`px-4 py-3 text-sm font-semibold ${
                  activeTab === "exits"
                      ? "border-b-2 border-ink text-ink"
                      : "text-muted"
              }`}
          >
            Exit requests
          </button>
        </div>

        {activeTab === "exits" && <ExitRequestsPanel canDecide={isAdmin} onChanged={loadData} />}

        {activeTab === "suppliers" && (
        <Card>
          <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-semibold text-ink">Supplier Directory</h2>
              <p className="text-sm text-muted">
                {filteredSuppliers.length} supplier(s) found
              </p>
            </div>

            <div className="relative w-full sm:w-80">
              <Search
                  size={17}
                  className="absolute left-3 top-1/2 -translate-y-1/2 text-muted"
              />
              <input
                  value={search}
                  onChange={(event) => setSearch(event.target.value)}
                  placeholder="Search suppliers..."
                  className="h-10 w-full rounded-xl border border-line pl-10 pr-3 text-sm outline-none focus:border-ink"
              />
            </div>
          </div>

          {loading ? (
              <Skeleton rows={5} />
          ) : filteredSuppliers.length === 0 ? (
              <p className="py-8 text-center text-sm text-muted">
                No suppliers found.
              </p>
          ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[850px] text-left text-sm">
                  <thead>
                  <tr className="border-b border-line text-muted">
                    <th className="px-3 py-3">Supplier</th>
                    <th className="px-3 py-3">GST Number</th>
                    <th className="px-3 py-3">Contact</th>
                    <th className="px-3 py-3">Categories</th>
                    <th className="px-3 py-3">Rating</th>
                    <th className="px-3 py-3">Status</th>
                    <th className="px-3 py-3">Actions</th>
                  </tr>
                  </thead>

                  <tbody>
                  {filteredSuppliers.map((supplier) => (
                      <tr
                          key={supplier.id}
                          className="border-b border-line last:border-0"
                      >
                        <td className="px-3 py-4">
                          <button
                              type="button"
                              onClick={() => openScorecard(supplier)}
                              title="Open scorecard"
                              className="cursor-pointer text-left font-semibold text-ink underline decoration-line underline-offset-4 hover:decoration-amber"
                          >
                            {supplier.legalName}
                          </button>
                          <p className="text-xs text-muted">
                            {supplier.supplierCode}
                          </p>
                        </td>

                        <td className="px-3 py-4">
                          {supplier.gstNumber || "—"}
                        </td>

                        <td className="px-3 py-4">
                          <p>{supplier.contactPerson || "—"}</p>
                          <p className="text-xs text-muted">{supplier.email}</p>
                          {supplier.portalLogin ? (
                              <p className="mt-1 inline-flex items-center gap-1 text-xs font-medium text-green-700">
                                <KeyRound size={12} aria-hidden="true" />
                                Portal login ready
                              </p>
                          ) : supplier.status === "PENDING_VERIFICATION" ? (
                              <p className="mt-1 text-xs text-muted">Portal login after approval</p>
                          ) : (
                              <p className="mt-1 text-xs text-muted">No portal login</p>
                          )}
                        </td>

                        <td className="px-3 py-4">
                          {supplier.categoryNames?.join(", ") || "—"}
                        </td>

                        <td className="px-3 py-4">
                          {renderRating(supplier.rating)}
                        </td>

                        <td className="px-3 py-4">
                          <StatusBadge status={supplier.status} />
                        </td>

                        <td className="px-3 py-4">
                          {renderActions(supplier)}
                        </td>
                      </tr>
                  ))}
                  </tbody>
                </table>
              </div>
          )}
        </Card>
              )}

        {activeTab === "catalog" && (
            <Card>
              <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h2 className="text-lg font-semibold text-ink">Supplier Catalog</h2>
                  <p className="text-sm text-muted">
                    {catalogItems.length} catalog item(s) found
                  </p>
                </div>

                <Button icon={Plus} onClick={openNewCatalogForm}>
                  Add Catalog Item
                </Button>
              </div>

              {catalogLoading ? (
                  <Skeleton rows={5} />
              ) : catalogItems.length === 0 ? (
                  <p className="py-8 text-center text-sm text-muted">
                    No catalog items found.
                  </p>
              ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full min-w-[800px] text-left text-sm">
                      <thead>
                      <tr className="border-b border-line text-muted">
                        <th className="px-3 py-3">Supplier</th>
                        <th className="px-3 py-3">Item</th>
                        <th className="px-3 py-3">Price (₹)</th>
                        <th className="px-3 py-3">Stock</th>
                        <th className="px-3 py-3">Lead Time (days)</th>
                        <th className="px-3 py-3">Actions</th>
                      </tr>
                      </thead>

                      <tbody>
                      {catalogItems.map((item) => (
                          <tr
                              key={item.id}
                              className="border-b border-line last:border-0"
                          >
                            <td className="px-3 py-4">
                              {item.supplierName || item.supplier?.legalName || "—"}
                            </td>
                            <td className="px-3 py-4 font-medium text-ink">
                              {item.itemName}
                            </td>
                            <td className="px-3 py-4">
                              ₹{Number(item.unitPrice || 0).toFixed(2)}
                              {item.unit ? ` / ${item.unit}` : ""}
                            </td>
                            <td className="px-3 py-4">
                              {item.availableQty ?? "—"}
                            </td>
                            <td className="px-3 py-4">
                              {item.leadTimeDays ?? "—"}
                            </td>
                            <td className="px-3 py-4">
                              <Button
                                  size="sm"
                                  variant="secondary"
                                  onClick={() => openEditCatalogForm(item)}
                              >
                                Edit
                              </Button>
                            </td>
                          </tr>
                      ))}
                      </tbody>
                    </table>
                  </div>
              )}
            </Card>
        )}

        {showCatalogForm && (
            <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
              <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">

                <div className="mb-5 flex items-center justify-between">
                  <h2 className="text-xl font-bold text-ink">
                    {editingCatalogItem ? "Edit Catalog Item" : "Add Catalog Item"}
                  </h2>

                  <button
                      type="button"
                      onClick={() => setShowCatalogForm(false)}
                      className="rounded-lg p-2 hover:bg-sand"
                  >
                    <X size={20} />
                  </button>
                </div>

                <form onSubmit={saveCatalogItem} className="space-y-4">

                  <label className="block space-y-1">
                    <span className="text-sm font-medium text-ink">Supplier *</span>
                    <select
                        required
                        value={catalogForm.supplierId}
                        onChange={(event) =>
                            updateCatalogField("supplierId", event.target.value)
                        }
                        className="h-10 w-full rounded-lg border border-line px-3 text-sm"
                    >
                      <option value="">Select Supplier</option>
                      {suppliers
                          .filter((supplier) => supplier.status === "ACTIVE")
                          .map((supplier) => (
                              <option key={supplier.id} value={supplier.id}>
                                {supplier.legalName}
                              </option>
                          ))}
                    </select>
                  </label>
                  <label className="block space-y-1">
                    <span className="text-sm font-medium text-ink">Category *</span>
                    <select
                        required
                        value={catalogForm.categoryId}
                        onChange={(event) =>
                            updateCatalogField("categoryId", event.target.value)
                        }
                        className="h-10 w-full rounded-lg border border-line px-3 text-sm"
                    >
                      <option value="">Select Category</option>
                      {categories.map((category) => (
                          <option key={category.id} value={category.id}>
                            {category.name}
                          </option>
                      ))}
                    </select>
                  </label>
                  <div className="grid gap-4 sm:grid-cols-2">
                    <label className="block space-y-1">
                      <span className="text-sm font-medium text-ink">Item Name *</span>
                      <input
                          required
                          type="text"
                          value={catalogForm.itemName}
                          onChange={(event) =>
                              updateCatalogField("itemName", event.target.value)
                          }
                          className="h-10 w-full rounded-lg border border-line px-3 text-sm"
                          placeholder="Enter item name"
                      />
                    </label>

                    <label className="block space-y-1">
                      <span className="text-sm font-medium text-ink">Unit *</span>
                      <input
                          required
                          type="text"
                          value={catalogForm.unit}
                          onChange={(event) =>
                              updateCatalogField("unit", event.target.value)
                          }
                          className="h-10 w-full rounded-lg border border-line px-3 text-sm"
                          placeholder="e.g. kg, litre, piece"
                      />
                    </label>
                  </div>
                  <div className="grid gap-4 sm:grid-cols-2">
                    <label className="block space-y-1">
                      <span className="text-sm font-medium text-ink">Unit Price (₹) *</span>
                      <input
                          required
                          type="number"
                          min="0.01"
                          step="0.01"
                          value={catalogForm.unitPrice}
                          onChange={(event) =>
                              updateCatalogField("unitPrice", event.target.value)
                          }
                          className="h-10 w-full rounded-lg border border-line px-3 text-sm"
                          placeholder="Enter price"
                      />
                    </label>

                    <label className="block space-y-1">
                      <span className="text-sm font-medium text-ink">Available Stock *</span>
                      <input
                          required
                          type="number"
                          min="0"
                          step="0.01"
                          value={catalogForm.availableQty}
                          onChange={(event) =>
                              updateCatalogField("availableQty", event.target.value)
                          }
                          className="h-10 w-full rounded-lg border border-line px-3 text-sm"
                          placeholder="Enter quantity"
                      />
                    </label>
                  </div>
                  <label className="block space-y-1">
                    <span className="text-sm font-medium text-ink">
                         Lead Time (days) *
                    </span>
                    <input
                        required
                        type="number"
                        min="1"
                        step="1"
                        value={catalogForm.leadTimeDays}
                        onChange={(event) =>
                            updateCatalogField("leadTimeDays", event.target.value)
                        }
                        className="h-10 w-full rounded-lg border border-line px-3 text-sm"
                        placeholder="Enter delivery days"
                    />
                  </label>
                  <div className="flex justify-end gap-3 pt-3">
                    <Button
                        type="button"
                        variant="secondary"
                        onClick={() => setShowCatalogForm(false)}
                    >
                      Cancel
                    </Button>

                    <Button
                        type="submit"
                        loading={catalogSaving}
                    >
                      {editingCatalogItem ? "Update Catalog Item" : "Add Catalog Item"}
                    </Button>
                  </div>
                </form>
              </div>
            </div>
        )}


        {showRegister && (
            <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
              <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">
                <div className="mb-5 flex items-center justify-between">
                  <h2 className="text-xl font-bold text-ink">
                    Register Supplier
                  </h2>
                  <button
                      type="button"
                      onClick={() => setShowRegister(false)}
                      className="rounded-lg p-2 hover:bg-sand"
                  >
                    <X size={20} />
                  </button>
                </div>

                <form onSubmit={registerSupplier} className="space-y-4">
                  <div className="grid gap-4 sm:grid-cols-2">
                    {[
                      ["legalName", "Legal Name", true],
                      ["contactPerson", "Contact Person"],
                      ["email", "Email", true],
                      ["phone", "Phone"],
                      ["gstNumber", "GST Number"],
                      ["panNumber", "PAN Number"],
                      ["addressLine", "Address"],
                      ["city", "City"],
                      ["state", "State"],
                      ["paymentTerms", "Payment Terms"],
                    ].map(([field, label, required]) => (
                        <label key={field} className="space-y-1">
                    <span className="text-sm font-medium text-ink">
                      {label} {required && "*"}
                    </span>
                          <input
                              required={Boolean(required)}
                              type={field === "email" ? "email" : "text"}
                              value={form[field]}
                              onChange={(event) =>
                                  updateField(field, event.target.value)
                              }
                              className="h-10 w-full rounded-lg border border-line px-3 text-sm outline-none focus:border-ink"
                          />
                        </label>
                    ))}
                  </div>

                  <div>
                    <p className="mb-2 text-sm font-semibold text-ink">
                      Supplier Categories *
                    </p>

                    {categories.length === 0 ? (
                        <p className="text-sm text-muted">
                          No active categories available.
                        </p>
                    ) : (
                        <div className="grid gap-2 sm:grid-cols-2">
                          {categories.map((category) => (
                              <label
                                  key={category.id}
                                  className="flex items-center gap-2 rounded-lg border border-line p-3 text-sm"
                              >
                                <input
                                    type="checkbox"
                                    checked={form.categoryIds.includes(category.id)}
                                    onChange={() => toggleCategory(category.id)}
                                />
                                {category.name}
                              </label>
                          ))}
                        </div>
                    )}
                  </div>

                  <div className="flex justify-end gap-3 pt-3">
                    <Button
                        type="button"
                        variant="secondary"
                        onClick={() => setShowRegister(false)}
                    >
                      Cancel
                    </Button>
                    <Button
                        type="submit"
                        loading={saving}
                        disabled={categories.length === 0}
                    >
                      Register Supplier
                    </Button>
                  </div>
                </form>
              </div>
            </div>
        )}

        <Dialog
            open={Boolean(scorecardFor)}
            width={860}
            title={scorecardFor ? `Scorecard · ${scorecardFor.legalName}` : "Scorecard"}
            onClose={() => setScorecardFor(null)}
        >
          {scorecard ? (
              <ScorecardView card={scorecard} />
          ) : (
              <div className="grid gap-3 sm:grid-cols-3" role="status" aria-label="Loading">
                {Array.from({ length: 6 }).map((_, i) => <div key={i} className="shimmer h-24 rounded-xl" />)}
              </div>
          )}
        </Dialog>

        {selectedSupplier && (
            <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
              <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
                <div className="mb-4 flex items-center justify-between">
                  <h2 className="text-lg font-bold text-ink">
                    {actionTitle()}
                  </h2>
                  <button
                      type="button"
                      onClick={() => setSelectedSupplier(null)}
                      className="rounded-lg p-2 hover:bg-sand"
                  >
                    <X size={20} />
                  </button>
                </div>

                <p className="mb-4 text-sm text-muted">
                  Supplier:{" "}
                  <strong className="text-ink">
                    {selectedSupplier.legalName}
                  </strong>
                </p>

                {actionStatus === "ACTIVE" && !selectedSupplier.portalLogin && (
                    <p className="mb-4 rounded-lg bg-sand p-3 text-sm text-ink">
                      This also creates the supplier&apos;s portal login for{" "}
                      <strong>{selectedSupplier.email}</strong> and emails them how to set a password
                      (with Forgot password on the sign-in page).
                    </p>
                )}

                <form onSubmit={updateSupplierStatus} className="space-y-4">
                  <label className="block space-y-1">
                <span className="text-sm font-medium text-ink">
                  Remarks
                  {actionStatus !== "ACTIVE" && " *"}
                </span>
                    <textarea
                        value={remarks}
                        onChange={(event) => setRemarks(event.target.value)}
                        required={actionStatus !== "ACTIVE"}
                        maxLength={500}
                        rows={3}
                        placeholder="Enter remarks..."
                        className="w-full rounded-lg border border-line p-3 text-sm outline-none focus:border-ink"
                    />
                  </label>

                  <div className="flex justify-end gap-3">
                    <Button
                        type="button"
                        variant="secondary"
                        onClick={() => setSelectedSupplier(null)}
                    >
                      Cancel
                    </Button>
                    <Button type="submit" loading={saving}>
                      Confirm
                    </Button>
                  </div>
                </form>
              </div>
            </div>
        )}
      </div>
  );
}
