import { useCallback, useEffect, useState } from "react";
import api, { unwrap } from "../api/client";

const EMPTY = {
  pendingApprovals: 0,
  requisitionUpdates: 0,
  purchaseOrderUpdates: 0,
  newSupplierOrders: 0,
  supplierDecisions: 0,
  complaintsWaiting: 0,
  invoicesToProcess: 0,
  unreadMessages: 0,
  quoteRequests: 0,
};
const REFRESH_MS = 30000;

// Numbers on the menu (GET /api/notifications/counts).
// - refreshed every 30 s, when the page changes, and right after any save (approve, accept, ...)
// - opening Requisitions or Purchase Orders marks that page's updates as seen
// poOnRequisitions: users without a Purchase Orders menu (employees) see PO news on Requisitions
export function useSidebarCounts(user, pathname, poOnRequisitions) {
  const [counts, setCounts] = useState(EMPTY);
  const signedIn = Boolean(user);

  const load = useCallback(async () => {
    try {
      setCounts(unwrap(await api.get("/notifications/counts")));
    } catch {
      // keep the last numbers; the badge is only a hint
    }
  }, []);

  // Every 30 seconds while the tab is visible
  useEffect(() => {
    if (!signedIn) return undefined;
    const first = setTimeout(load, 0);
    const timer = setInterval(() => {
      if (!document.hidden) load();
    }, REFRESH_MS);
    return () => {
      clearTimeout(first);
      clearInterval(timer);
    };
  }, [signedIn, load]);

  // Right after a change anywhere in the app (approve, submit, accept, dispatch ...)
  useEffect(() => {
    if (!signedIn) return undefined;
    const id = api.interceptors.response.use((response) => {
      const method = response.config?.method;
      const url = response.config?.url ?? "";
      if (method && method !== "get" && !url.startsWith("/notifications")) {
        setTimeout(load, 300);
      }
      return response;
    });
    return () => api.interceptors.response.eject(id);
  }, [signedIn, load]);

  // Opening a page clears its badge
  useEffect(() => {
    if (!signedIn) return undefined;
    const groups = [];
    if (pathname.startsWith("/requisitions")) {
      groups.push("REQUISITIONS");
      if (poOnRequisitions) groups.push("PURCHASE_ORDERS");
    }
    if (pathname.startsWith("/purchase-orders")) groups.push("PURCHASE_ORDERS");

    if (groups.length === 0) {
      const timer = setTimeout(load, 0);
      return () => clearTimeout(timer);
    }
    (async () => {
      try {
        let latest = null;
        for (const group of groups) {
          latest = unwrap(await api.post("/notifications/seen", null, { params: { group } }));
        }
        if (latest) setCounts(latest);
      } catch {
        // ignore; the next refresh will try again
      }
    })();
    return undefined;
  }, [signedIn, pathname, poOnRequisitions, load]);

  return counts;
}

// Which number goes on which menu item
export function badgeFor(path, counts, poOnRequisitions) {
  switch (path) {
    case "/approvals":
      return { count: counts.pendingApprovals, urgent: true };
    case "/requisitions":
      return {
        count: counts.requisitionUpdates + (poOnRequisitions ? counts.purchaseOrderUpdates : 0),
        urgent: false,
      };
    case "/purchase-orders":
      // PO news + unread supplier chat messages; red when a supplier is waiting for a reply
      return {
        count: counts.purchaseOrderUpdates + (counts.unreadMessages ?? 0),
        urgent: (counts.unreadMessages ?? 0) > 0,
      };
    case "/supplier/orders":
      return { count: counts.newSupplierOrders + (counts.unreadMessages ?? 0), urgent: true };
    case "/suppliers":
      return { count: counts.supplierDecisions, urgent: true };
    case "/complaints":
    case "/supplier/complaints":
      return { count: counts.complaintsWaiting, urgent: true };
    case "/quotations":
    case "/supplier/quotations":
      return { count: counts.quoteRequests ?? 0, urgent: true };
    case "/payments":
      return { count: counts.invoicesToProcess, urgent: true };
    default:
      return { count: 0, urgent: false };
  }
}
