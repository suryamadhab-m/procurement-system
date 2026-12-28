import { useEffect, useState } from "react";
import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import { useToast } from "../components/ui/toastContext";

const EMPTY_FORM = { unitPrice: "", availableQty: "", leadTimeDays: "" };

function formatAmount(amount) {
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 2,
  }).format(amount ?? 0);
}

export default function SupplierCatalog() {
  const toast = useToast();
  const [items, setItems] = useState([]);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;

    api.get("/supplier-portal/catalog")
      .then((response) => {
        if (active) setItems(unwrap(response) || []);
      })
      .catch((err) => {
        const message = errorMessage(err);
        if (active) {
          setError(message);
          toast(message, "error");
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [toast]);

  const startEditing = (item) => {
    setEditing(item);
    setForm({
      unitPrice: String(item.unitPrice),
      availableQty: String(item.availableQty),
      leadTimeDays: String(item.leadTimeDays),
    });
    setError("");
  };

  const saveItem = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError("");

    try {
      const response = await api.patch(`/supplier-portal/catalog/${editing.id}`, {
        unitPrice: Number(form.unitPrice),
        availableQty: Number(form.availableQty),
        leadTimeDays: Number(form.leadTimeDays),
      });
      const updated = unwrap(response);
      setItems((current) => current.map((item) => item.id === updated.id ? updated : item));
      setEditing(null);
      toast("Catalog item updated.", "success");
    } catch (err) {
      const message = errorMessage(err);
      setError(message);
      toast(message, "error");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader title="My catalog" subtitle="Manage prices, available stock and lead times for your products." />

      {error && !editing && (
        <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-line bg-white p-6 text-sm text-muted">Loading catalog…</div>
      ) : items.length === 0 ? (
        <div className="rounded-xl border border-line bg-white p-6 text-sm text-muted">
          No active catalog products are linked to your supplier account.
        </div>
      ) : (
        <div className="overflow-x-auto rounded-xl border border-line bg-white">
          <table className="w-full min-w-[720px] border-collapse text-sm">
            <thead className="bg-[#FBF7EF] text-left text-xs text-muted">
              <tr>
                <th className="px-4 py-3 font-semibold">Product</th>
                <th className="px-4 py-3 font-semibold">Category</th>
                <th className="px-4 py-3 text-right font-semibold">Price</th>
                <th className="px-4 py-3 text-right font-semibold">Stock</th>
                <th className="px-4 py-3 text-right font-semibold">Lead time</th>
                <th className="px-4 py-3 text-right font-semibold">Action</th>
              </tr>
            </thead>
            <tbody>
              {items.map((item) => (
                <tr key={item.id} className="border-t border-line-soft">
                  <td className="px-4 py-3">
                    <span className="block font-semibold text-ink">{item.itemName}</span>
                    <span className="text-xs text-muted">Per {item.unit}</span>
                  </td>
                  <td className="px-4 py-3 text-text">{item.categoryName}</td>
                  <td className="px-4 py-3 text-right text-text">{formatAmount(item.unitPrice)}</td>
                  <td className="px-4 py-3 text-right text-text">{item.availableQty} {item.unit}</td>
                  <td className="px-4 py-3 text-right text-text">{item.leadTimeDays} days</td>
                  <td className="px-4 py-3 text-right">
                    <button
                      type="button"
                      onClick={() => startEditing(item)}
                      className="cursor-pointer rounded-lg border border-line px-3 py-1.5 text-xs font-semibold text-ink hover:border-amber"
                    >
                      Edit
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {editing && (
        <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/40 p-4">
          <section
            role="dialog"
            aria-modal="true"
            aria-labelledby="edit-catalog-title"
            className="w-full max-w-lg rounded-2xl bg-white p-6 shadow-xl"
          >
            <h2 id="edit-catalog-title" className="m-0 font-display text-xl font-bold text-ink">
              Edit {editing.itemName}
            </h2>
            {error && (
              <div role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
                {error}
              </div>
            )}
            <form className="mt-5 space-y-4" onSubmit={saveItem}>
              <label className="block text-sm font-medium text-text" htmlFor="catalog-price">
                Unit price (INR)
                <input
                  id="catalog-price"
                  type="number"
                  min="0.01"
                  step="0.01"
                  required
                  value={form.unitPrice}
                  onChange={(event) => setForm({ ...form, unitPrice: event.target.value })}
                  className="mt-1 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber"
                />
              </label>
              <label className="block text-sm font-medium text-text" htmlFor="catalog-stock">
                Available stock ({editing.unit})
                <input
                  id="catalog-stock"
                  type="number"
                  min="0"
                  step="0.01"
                  required
                  value={form.availableQty}
                  onChange={(event) => setForm({ ...form, availableQty: event.target.value })}
                  className="mt-1 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber"
                />
              </label>
              <label className="block text-sm font-medium text-text" htmlFor="catalog-lead">
                Lead time (days)
                <input
                  id="catalog-lead"
                  type="number"
                  min="1"
                  step="1"
                  required
                  value={form.leadTimeDays}
                  onChange={(event) => setForm({ ...form, leadTimeDays: event.target.value })}
                  className="mt-1 h-11 w-full rounded-lg border border-line px-3 outline-none focus:border-amber"
                />
              </label>
              <div className="flex justify-end gap-3 pt-2">
                <button
                  type="button"
                  onClick={() => setEditing(null)}
                  disabled={saving}
                  className="cursor-pointer rounded-lg border border-line px-4 py-2 text-sm font-semibold text-ink"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="cursor-pointer rounded-lg bg-ink px-4 py-2 text-sm font-semibold text-white disabled:opacity-60"
                >
                  {saving ? "Saving…" : "Save changes"}
                </button>
              </div>
            </form>
          </section>
        </div>
      )}
    </div>
  );
}
