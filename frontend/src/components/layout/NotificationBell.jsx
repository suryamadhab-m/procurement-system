import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Bell,
  X,
  Mail,
  AlertTriangle,
  CheckCircle,
  Package,
  Clock,
  Truck,
} from "lucide-react";

import api, { unwrap } from "../../api/client";
import { useCurrentUser } from "./userContext";
import { formatDateTime } from "../../lib/format";

const ICONS = {
  REQUISITION_APPROVED: CheckCircle,
  REQUISITION_REJECTED: X,
  REQUISITION_RETURNED: AlertTriangle,
  APPROVAL_REQUIRED: Mail,
  PO_CREATED: Package,
  PO_SENT: Truck,
  PO_CONFIRMED: CheckCircle,
  PO_RECEIPT: Truck,
  PO_CLOSED: CheckCircle,
  PO_CANCELLED: X,
  PO_REMINDER_SENT: Clock,
  SUPPLIER_EVALUATED: CheckCircle,
  SUPPLIER_VERIFIED: CheckCircle,
  SUPPLIER_SUSPENDED: AlertTriangle,
  SUPPLIER_BLACKLISTED: X,
};

// Where a click on a notification goes. Milestone 5 notices (complaints, invoices, suppliers) have no record id.
function targetFor(notification, isSupplier) {
  const type = notification.type ?? "";
  if (type.startsWith("COMPLAINT_")) return isSupplier ? "/supplier/complaints" : "/complaints";
  if (type.startsWith("INVOICE_") || type === "PAYMENT_MADE") return isSupplier ? "/supplier/invoices" : "/payments";
  if (type.startsWith("SUPPLIER_") && !type.startsWith("SUPPLIER_PO_")) {
    return isSupplier ? "/supplier/partnership" : "/suppliers";
  }
  if (type.startsWith("RFQ_")) return isSupplier ? "/supplier/quotations" : "/quotations";
  // Something waits for this approver's decision: open Approvals, where they can act
  if (["APPROVAL_REQUIRED", "APPROVAL_DUE_SOON", "APPROVAL_OVERDUE", "APPROVAL_ESCALATED", "APPROVAL_DELEGATED"].includes(type)) {
    return "/approvals";
  }
  if (isSupplier) {
    return notification.referenceType === "PURCHASE_ORDER" && notification.referenceId
      ? `/supplier/orders/${notification.referenceId}`
      : "/supplier/orders";
  }
  if (!notification.referenceId) return null;
  if (notification.referenceType === "PURCHASE_ORDER") return `/purchase-orders/${notification.referenceId}`;
  if (notification.referenceType === "REQUISITION") return `/requisitions/${notification.referenceId}`;
  return null;
}

export default function NotificationBell({ userId }) {
  const isSupplier = Boolean(useCurrentUser()?.roles?.includes("SUPPLIER"));
  const [count, setCount] = useState(0);
  const [notifications, setNotifications] = useState([]);
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);

  const navigate = useNavigate();

  // Fetch unread notification count

  const fetchCount = useCallback(async () => {
    if (!userId) return;

    try {
      const res = await api.get("/notifications/unread-count");

      const result = unwrap(res);

      // Support both wrapped and unwrapped API responses
      const unreadCount =
        result?.data?.count ??
        result?.count ??
        res?.data?.data?.count ??
        res?.data?.count ??
        0;

      console.log("Notification API response:", res);
      console.log("Extracted unread count:", unreadCount);

      setCount(Number(unreadCount));
    } catch (err) {
      console.error("Failed to fetch unread count:", err);
    }
  }, [userId]);

  // Fetch notification list
  const fetchNotifications = useCallback(async () => {
    if (!userId) return;

    setLoading(true);

    try {
      const res = await api.get("/notifications");

      setNotifications(
        (unwrap(res) ?? []).map((n) => ({ ...n, read: n.isRead })),
      );
    } catch (err) {
      console.error("Failed to fetch notifications:", err);
    } finally {
      setLoading(false);
    }
  }, [userId]);

  // mark a notification as read
  const markAsRead = async (id) => {
    try {
      await api.patch(`/notifications/${id}/read`);

      setNotifications((prev) =>
        prev.map((notification) =>
          notification.id === id
            ? { ...notification, read: true }
            : notification,
        ),
      );

      setCount((prev) => Math.max(0, prev - 1));
    } catch (err) {
      console.error("Failed to mark notification as read:", err);
    }
  };

  // Handle notification click
  const handleNotificationClick = async (notification) => {
    if (!notification.read) {
      await markAsRead(notification.id);
    }

    const target = targetFor(notification, isSupplier);
    if (target) navigate(target);

    setOpen(false);
  };

  // Fetch count on mount and refresh every 30 seconds
  useEffect(() => {
    fetchCount();

    const interval = setInterval(fetchCount, 30000);

    return () => clearInterval(interval);
  }, [fetchCount]);

  // Fetch notifications when dropdown opens
  useEffect(() => {
    if (open) {
      fetchNotifications();
    }
  }, [open, fetchNotifications]);

  if (!userId) return null;

  return (
    <div className="relative">
      {/* Notification Bell */}
      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-label={`Notifications${count > 0 ? `, ${count} unread` : ""}`}
        aria-expanded={open}
        className="relative flex h-11 w-11 cursor-pointer items-center justify-center rounded-[10px] border border-line bg-white text-ink hover:border-amber"
      >
        <Bell size={18} aria-hidden="true" />

        {count > 0 && (
          <span className="absolute -right-1 -top-1 flex h-5 w-5 items-center justify-center rounded-full bg-danger text-[10px] font-bold text-white">
            {count > 9 ? "9+" : count}
          </span>
        )}
      </button>

      {/* Background overlay */}
      {open && (
        <div
          className="fixed inset-0 z-40"
          onClick={() => setOpen(false)}
          aria-hidden="true"
        />
      )}

      {/* Notification dropdown */}
      {open && (
        <div
          className="fixed right-4 top-14 z-50 w-80 max-w-[calc(100vw-1rem)] origin-top-right rounded-2xl border border-line bg-white shadow-xl animate-in fade-in-20 zoom-in-95 duration-150"
          role="dialog"
          aria-label="Notifications"
        >
          {/* Header */}
          <div className="flex items-center justify-between border-b border-line px-4 py-3">
            <h3 className="font-semibold text-ink">Notifications</h3>

            <span className="text-xs text-muted">{count} unread</span>
          </div>

          {/* Notification list */}
          <div className="max-h-[400px] overflow-y-auto">
            {loading ? (
              <div className="p-4 text-center text-sm text-muted">
                Loading...
              </div>
            ) : notifications.length === 0 ? (
              <div className="p-4 text-center text-sm text-muted">
                No notifications yet
              </div>
            ) : (
              <ul className="divide-y divide-line">
                {notifications.map((notification) => {
                  const IconComponent = ICONS[notification.type] || Bell;

                  return (
                    <li key={notification.id}>
                      <button
                        type="button"
                        onClick={() => handleNotificationClick(notification)}
                        className={`flex w-full cursor-pointer items-start gap-3 p-3.5 text-left transition-colors hover:bg-sand ${
                          !notification.read ? "bg-[#FEFBF5]" : ""
                        }`}
                      >
                        {/* Icon */}
                        <div
                          className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-[10px] ${
                            notification.read ? "bg-line" : "bg-amber/15"
                          }`}
                        >
                          <IconComponent
                            size={16}
                            className={
                              notification.read ? "text-muted" : "text-amber"
                            }
                            aria-hidden="true"
                          />
                        </div>

                        {/* Notification content */}
                        <div className="min-w-0 flex-1">
                          <div className="flex items-center justify-between gap-2">
                            <p
                              className={`text-sm font-medium ${
                                !notification.read ? "text-ink" : "text-muted"
                              }`}
                            >
                              {notification.title}
                            </p>

                            <time className="whitespace-nowrap text-[11px] text-muted">
                              {formatDateTime(notification.createdAt)}
                            </time>
                          </div>

                          <p className="mt-1 line-clamp-2 text-sm text-muted">
                            {notification.message}
                          </p>

                          {notification.referenceType &&
                            notification.referenceId && (
                              <p className="mt-1.5 text-xs font-medium text-amber-dark">
                                {notification.referenceType === "REQUISITION"
                                  ? "PR"
                                  : "PO"}
                                - {notification.referenceId}
                              </p>
                            )}
                        </div>

                        {/* Unread indicator */}
                        {!notification.read && (
                          <div
                            className="mt-2 h-2 w-2 shrink-0 rounded-full bg-amber"
                            aria-label="Unread"
                          />
                        )}
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>

          {/* Footer */}
          <div className="border-t border-line px-4 py-2">
            <button
              type="button"
              onClick={() => setOpen(false)}
              className="w-full text-center text-sm text-muted hover:text-ink"
            >
              Close
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
