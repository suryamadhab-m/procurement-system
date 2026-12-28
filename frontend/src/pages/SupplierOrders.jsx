import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import api, { errorMessage, unwrap } from "../api/client";
import DataTable from "../components/ui/DataTable";
import PageHeader from "../components/ui/PageHeader";
import StatusBadge from "../components/ui/StatusBadge";
import { useToast } from "../components/ui/toastContext";

function formatAmount(amount, currency = "INR") {
  if (amount == null) return "—";

  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency,
    maximumFractionDigits: 2,
  }).format(amount);
}

function formatDate(date) {
  if (!date) return "—";

  return new Date(`${date}T00:00:00`).toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

const COLUMNS = [
  {
    key: "poNumber",
    header: "PO number",
    sortable: true,
    render: (order) => <span className="font-semibold text-ink">{order.poNumber}</span>,
  },
  {
    key: "orderDate",
    header: "Order date",
    sortable: true,
    render: (order) => formatDate(order.orderDate),
  },
  {
    key: "status",
    header: "Status",
    render: (order) => <StatusBadge status={order.status} />,
  },
  {
    key: "expectedDeliveryDate",
    header: "Expected delivery",
    sortable: true,
    render: (order) => formatDate(order.expectedDeliveryDate),
  },
  {
    key: "grandTotal",
    header: "Total",
    align: "right",
    sortable: true,
    render: (order) => formatAmount(order.grandTotal, order.currency),
  },
];

export default function SupplierOrders() {
  const navigate = useNavigate();
  const toast = useToast();
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;

    const fetchOrders = async () => {
      try {
        const response = await api.get("/supplier/orders");
        const data = unwrap(response);
        if (active) setOrders(Array.isArray(data) ? data : []);
      } catch (err) {
        const message = errorMessage(err);
        if (active) {
          setError(message);
          toast(message, "error");
        }
      } finally {
        if (active) setLoading(false);
      }
    };

    fetchOrders();
    return () => {
      active = false;
    };
  }, [toast]);

  return (
    <div className="space-y-6">
      <PageHeader
        title="Supplier orders"
        subtitle="Purchase orders issued to your organization"
      />

      {error && (
        <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
          {error}
        </div>
      )}

      <DataTable
        columns={COLUMNS}
        rows={orders}
        loading={loading}
        rowKey="id"
        onRowClick={(order) => navigate(`/supplier/orders/${order.id}`)}
        emptyTitle="No purchase orders yet"
        emptyText="Purchase orders addressed to your organization will appear here."
      />
    </div>
  );
}
