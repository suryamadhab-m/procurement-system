import {
  ChartColumn, ClipboardCheck, Factory, FileText, IndianRupee, LayoutDashboard, MessageSquareText, ScrollText,
  Scale, Settings, ShieldCheck, ShoppingCart, Users,
} from "lucide-react";

const APPROVERS = ["MANAGER", "PROCUREMENT_OFFICER", "FINANCE", "ADMIN"];
const PROCUREMENT = ["PROCUREMENT_OFFICER", "FINANCE", "ADMIN"];

// roles missing = every signed-in user can open it
export const NAV_ITEMS = [
  { path: "/dashboard", label: "Dashboard", icon: LayoutDashboard },
  { path: "/requisitions", label: "Requisitions", icon: FileText },
  { path: "/approvals", label: "Approvals", icon: ClipboardCheck, roles: APPROVERS },
  { path: "/purchase-orders", label: "Purchase Orders", icon: ShoppingCart, roles: PROCUREMENT },
  { path: "/quotations", label: "Quotations", icon: Scale, roles: PROCUREMENT },
  { path: "/suppliers", label: "Suppliers", icon: Factory, roles: PROCUREMENT },
  { path: "/reports", label: "Reports", icon: ChartColumn, roles: APPROVERS },
  { path: "/payments", label: "Payments", icon: IndianRupee, roles: PROCUREMENT },
  { path: "/complaints", label: "Complaints", icon: MessageSquareText },
  { path: "/audit-log", label: "Audit Log", icon: ScrollText, roles: ["FINANCE", "ADMIN"] },
  { path: "/roles", label: "Roles & access", icon: ShieldCheck },
  { path: "/users", label: "Users", icon: Users, roles: ["ADMIN"] },
  { path: "/settings", label: "Settings", icon: Settings, roles: ["ADMIN"] },
];

// Supplier portal menu (top bar)
export const SUPPLIER_NAV = [
  { path: "/supplier/orders", label: "My orders" },
  { path: "/supplier/quotations", label: "Quotations" },
  { path: "/supplier/catalog", label: "My catalog" },
  { path: "/supplier/invoices", label: "Invoices" },
  { path: "/supplier/scorecard", label: "Scorecard" },
  { path: "/supplier/complaints", label: "Complaints" },
  { path: "/supplier/partnership", label: "Partnership" },
];

// Finds the menu item for a URL, e.g. /purchase-orders/7 → Purchase Orders
export function navItemFor(pathname) {
  return NAV_ITEMS.find((item) => pathname === item.path || pathname.startsWith(item.path + "/"));
}