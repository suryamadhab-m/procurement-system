
import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";

import api, { errorMessage, unwrap } from "../api/client";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Button from "../components/ui/Button";
import DataTable from "../components/ui/DataTable";
import StatusBadge from "../components/ui/StatusBadge";
import FilterChips from "../components/ui/FilterChips";

export default function PurchaseOrders() {
  const navigate = useNavigate();

  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [filter, setFilter] = useState("ALL");
  const [search, setSearch] = useState("");

  useEffect(() => {
    loadOrders();
  }, []);

  async function loadOrders() {
    try {
      setLoading(true);
      setError("");

      const response = await api.get("/purchase-orders");
      setOrders(unwrap(response) || []);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  const filteredOrders = useMemo(() => {
    return orders.filter((order) => {
      const matchesStatus =
          filter === "ALL" || order.status === filter;

      const searchText = search.toLowerCase();

      const matchesSearch =
          (order.poNumber || "").toLowerCase().includes(searchText) ||
          (order.prNumber || "").toLowerCase().includes(searchText) ||
          (order.supplierName || "").toLowerCase().includes(searchText);

      return matchesStatus && matchesSearch;
    });
  }, [orders, filter, search]);

  const columns = [
    {
      key: "poNumber",
      header: "PO Number",
      sortable: true,
      render: (row) => (
          <span className="font-semibold text-ink">{row.poNumber}</span>
      ),
    },
    {
      key: "prNumber",
      header: "PR Number",
      sortable: true,
    },
    {
      key: "supplierName",
      header: "Supplier",
      sortable: true,
    },
    {
      key: "orderDate",
      header: "Order Date",
      sortable: true,
    },
    {
      key: "expectedDeliveryDate",
      header: "Expected Delivery",
      sortable: true,
    },
    {
      key: "grandTotal",
      header: "Total Amount",
      align: "right",
      sortable: true,
      render: (row) =>
          `${row.currency || "INR"} ${Number(row.grandTotal || 0).toLocaleString("en-IN", {
            minimumFractionDigits: 2,
          })}`,
    },
    {
      key: "status",
      header: "Status",
      render: (row) => <StatusBadge status={row.status} />,
    },
  ];

  const statusOptions = [
    { label: "All", value: "ALL" },
    { label: "Created", value: "CREATED" },
    { label: "Sent", value: "SENT" },
    { label: "Confirmed", value: "CONFIRMED" },
    { label: "Partially Delivered", value: "PARTIALLY_DELIVERED" },
    { label: "Delivered", value: "DELIVERED" },
    { label: "Closed", value: "CLOSED" },
    { label: "Cancelled", value: "CANCELLED" },
  ];

  return (
      <div className="space-y-6">
        <PageHeader
            title="Purchase Orders"
            subtitle="Manage purchase orders sent to suppliers and track deliveries."
            actions={
              <Button onClick={() => navigate("/purchase-orders/new")}>
                + New Purchase Order
              </Button>
            }
        />

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <Card>
            <p className="text-sm text-muted">Total Orders</p>
            <p className="mt-2 text-2xl font-bold text-ink">
              {orders.length}
            </p>
          </Card>

          <Card>
            <p className="text-sm text-muted">Active Orders</p>
            <p className="mt-2 text-2xl font-bold text-ink">
              {orders.filter((o) =>
                  ["SENT", "CONFIRMED", "PARTIALLY_DELIVERED"].includes(o.status)
              ).length}
            </p>
          </Card>

          <Card>
            <p className="text-sm text-muted">Delivered Orders</p>
            <p className="mt-2 text-2xl font-bold text-ink">
              {orders.filter((o) =>
                  ["DELIVERED", "CLOSED"].includes(o.status)
              ).length}
            </p>
          </Card>
        </div>

        <Card>
          <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
            <input
                type="text"
                placeholder="Search PO number, PR number or supplier..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full rounded-lg border border-line-soft px-3 py-2 text-sm sm:max-w-md"
            />

            <Button onClick={loadOrders}>Refresh</Button>
          </div>

          <div className="mb-4">
            <FilterChips
                options={statusOptions}
                value={filter}
                onChange={setFilter}
            />
          </div>

          {error && (
              <p className="mb-4 text-sm text-red-600">{error}</p>
          )}

          <DataTable
              columns={columns}
              rows={filteredOrders}
              loading={loading}
              rowKey="id"
              onRowClick={(row) =>
                  navigate(`/purchase-orders/${row.id}`)
              }
              emptyTitle="No purchase orders found"
              emptyText="Purchase orders will appear here once they are created."
          />
        </Card>
      </div>
  );
}
