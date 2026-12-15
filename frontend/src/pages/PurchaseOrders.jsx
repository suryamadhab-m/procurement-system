
import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";

import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import DataTable from "../components/ui/DataTable";
import StatusBadge from "../components/ui/StatusBadge";
import FilterChips from "../components/ui/FilterChips";
import { useToast } from "../components/ui/toastContext";

const STATUS_FILTERS = [
  { value: "ALL", label: "All" },
  { value: "CREATED", label: "Created" },
  { value: "SENT", label: "Sent" },
  { value: "CONFIRMED", label: "Confirmed" },
  { value: "PARTIALLY_DELIVERED", label: "Partially delivered" },
  { value: "DELIVERED", label: "Delivered" },
  { value: "CLOSED", label: "Closed" },
];

function formatAmount(amount, currency = "INR") {
  if (amount == null) return "—";

  try {
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency,
      maximumFractionDigits: 2,
    }).format(amount);
  } catch {
    return `${currency} ${amount}`;
  }
}

function formatDate(date) {
  if (!date) return "—";

  return new Date(`${date}T00:00:00`).toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

export default function PurchaseOrders() {
  const navigate = useNavigate();
  const toast = useToast();

  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [selectedStatus, setSelectedStatus] = useState("ALL");
  const [error, setError] = useState("");

  useEffect(() => {
    const fetchPurchaseOrders = async () => {
      try {
        setLoading(true);
        setError("");

        const response = await api.get("/purchase-orders");
        const data = unwrap(response);

        setOrders(Array.isArray(data) ? data : []);
      } catch (err) {
        const message = errorMessage(err);
        setError(message);
        toast(message, "error");
      } finally {
        setLoading(false);
      }
    };

    fetchPurchaseOrders();
  }, [toast]);

  const filteredOrders = useMemo(() => {
    if (selectedStatus === "ALL") return orders;

    return orders.filter((order) => order.status === selectedStatus);
  }, [orders, selectedStatus]);

  const filterOptions = useMemo(
      () =>
          STATUS_FILTERS.map((filter) => ({
            ...filter,
            count:
                filter.value === "ALL"
                    ? orders.length
                    : orders.filter((order) => order.status === filter.value).length,
          })),
      [orders]
  );

  const columns = [
    {
      key: "poNumber",
      header: "PO number",
      sortable: true,
      render: (row) => (
          <span className="font-semibold text-ink">{row.poNumber}</span>
      ),
    },
    {
      key: "supplierName",
      header: "Supplier",
      sortable: true,
    },
    {
      key: "grandTotal",
      header: "Total",
      align: "right",
      sortable: true,
      render: (row) => formatAmount(row.grandTotal, row.currency),
    },
    {
      key: "status",
      header: "Status",
      render: (row) => <StatusBadge status={row.status} />,
    },
    {
      key: "expectedDeliveryDate",
      header: "Expected delivery",
      sortable: true,
      render: (row) => formatDate(row.expectedDeliveryDate),
    },
  ];

  return (
      <div className="space-y-6">
        <PageHeader
            title="Purchase Orders"
            subtitle="Orders sent to suppliers and their delivery status"
            actions={
              <button
                  type="button"
                  onClick={() => navigate("/purchase-orders/new")}
                  className="rounded-lg bg-ink px-4 py-2.5 text-sm font-semibold text-white hover:opacity-90"
              >
                Create purchase order
              </button>
            }
        />

        <FilterChips
            options={filterOptions}
            value={selectedStatus}
            onChange={setSelectedStatus}
        />

        {error && (
            <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
              {error}
            </div>
        )}

        <DataTable
            columns={columns}
            rows={filteredOrders}
            loading={loading}
            rowKey="id"
            onRowClick={(row) => navigate(`/purchase-orders/${row.id}`)}
            emptyTitle="No purchase orders found"
            emptyText={
              selectedStatus === "ALL"
                  ? "No purchase orders have been created yet."
                  : `There are no purchase orders with ${selectedStatus.replaceAll("_", " ").toLowerCase()} status.`
            }
        />
      </div>
  );
}
