import { ChartColumn, ClipboardCheck, Factory, FileText, LayoutDashboard, ScrollText, ShoppingCart } from "lucide-react";

const APPROVERS = ["MANAGER", "PROCUREMENT_OFFICER", "FINANCE", "ADMIN"];
const PROCUREMENT = ["PROCUREMENT_OFFICER", "FINANCE", "ADMIN"];

// roles missing = every signed-in user can open it
export const NAV_ITEMS = [
  { path: "/dashboard", label: "Dashboard", icon: LayoutDashboard },
  { path: "/requisitions", label: "Requisitions", icon: FileText },
  { path: "/approvals", label: "Approvals", icon: ClipboardCheck, roles: APPROVERS },
  { path: "/purchase-orders", label: "Purchase Orders", icon: ShoppingCart, roles: PROCUREMENT },
  { path: "/suppliers", label: "Suppliers", icon: Factory, roles: PROCUREMENT },
  { path: "/reports", label: "Reports", icon: ChartColumn, roles: APPROVERS },
  { path: "/audit-log", label: "Audit Log", icon: ScrollText, roles: ["FINANCE", "ADMIN"] },
];

// Finds the menu item for a URL, e.g. /purchase-orders/7 → Purchase Orders
export function navItemFor(pathname) {
  return NAV_ITEMS.find((item) => pathname === item.path || pathname.startsWith(item.path + "/"));
}