
import { useCallback, useEffect, useMemo, useState } from "react";
import { Search, Plus, Star, X, CheckCircle, Ban, Pause } from "lucide-react";

import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Button from "../components/ui/Button";
import StatusBadge from "../components/ui/StatusBadge";
import { useToast } from "../components/ui/toastContext";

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

export default function Suppliers() {
  const toast = useToast();

  const [suppliers, setSuppliers] = useState([]);
  const [categories, setCategories] = useState([]);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);

  const [showRegister, setShowRegister] = useState(false);
  const [form, setForm] = useState(emptyForm);

  const [selectedSupplier, setSelectedSupplier] = useState(null);
  const [actionStatus, setActionStatus] = useState("");
  const [remarks, setRemarks] = useState("");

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

  useEffect(() => {
    loadData();
  }, [loadData]);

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
      await api.patch(`/suppliers/${selectedSupplier.id}/status`, {
        status: actionStatus,
        remarks: remarks.trim(),
      });

      toast(`Supplier status updated to ${actionStatus}.`);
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

  const renderActions = (supplier) => {
    if (supplier.status === "PENDING_VERIFICATION") {
      return (
          <Button
              size="sm"
              icon={CheckCircle}
              onClick={() => openStatusAction(supplier, "ACTIVE")}
          >
            Verify
          </Button>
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
            <Button
                icon={CheckCircle}
                onClick={() => openStatusAction(supplier, "ACTIVE")}
            >
              Verify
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

    return <span className="text-sm text-muted">No actions</span>;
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
              <p className="py-8 text-center text-sm text-muted">
                Loading suppliers...
              </p>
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
                          <p className="font-semibold text-ink">
                            {supplier.legalName}
                          </p>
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

        {selectedSupplier && (
            <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
              <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
                <div className="mb-4 flex items-center justify-between">
                  <h2 className="text-lg font-bold text-ink">
                    {actionStatus === "ACTIVE"
                        ? "Verify Supplier"
                        : actionStatus === "SUSPENDED"
                            ? "Suspend Supplier"
                            : "Blacklist Supplier"}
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
