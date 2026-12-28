import { useEffect, useState } from "react";
import { Navigate, NavLink, Outlet, useLocation } from "react-router-dom";
import api, {
  clearAuthToken,
  errorMessage,
  getAuthToken,
  unwrap,
} from "../../api/client";
import { NAV_ITEMS, navItemFor } from "../../lib/nav";
import { badgeFor, useSidebarCounts } from "../../lib/useSidebarCounts";
import { hasAnyRole, roleLabel } from "../../lib/roles";
import { UserContext } from "./userContext";
import Sidebar from "./Sidebar";
import Topbar from "./Topbar";
import UserSwitcher from "./UserSwitcher";
import MenuBadge from "./MenuBadge";
import Skeleton from "../ui/Skeleton";
import EmptyState from "../ui/EmptyState";

export default function Layout() {
  const token = getAuthToken();
  const [user, setUser] = useState(null);
  const [error, setError] = useState("");
  const [signedOut, setSignedOut] = useState(false);
  const { pathname } = useLocation();

  // Employees have no Purchase Orders menu, so their PO news shows on Requisitions
  const purchaseOrdersItem = NAV_ITEMS.find((item) => item.path === "/purchase-orders");
  const poOnRequisitions = Boolean(user) && !hasAnyRole(user, purchaseOrdersItem?.roles);
  const counts = useSidebarCounts(user, pathname, poOnRequisitions);
  const supplierBadge = badgeFor("/supplier/orders", counts, false);

  useEffect(() => {
    if (!token) return;
    api
      .get("/auth/me")
      .then((res) => setUser(unwrap(res)))
      .catch((err) => {
        if (err.response?.status === 401) {
          clearAuthToken();
          setSignedOut(true);
        } else {
          setError(errorMessage(err));
        }
      });
  }, [token]);

  if (!token || signedOut) return <Navigate to="/sign-in" replace />;

  if (error) {
    return (
      <div className="flex min-h-screen items-center justify-center p-6">
        <div className="max-w-md rounded-2xl border border-line bg-white p-8 text-center">
          <h1 className="m-0 font-display text-xl font-bold text-ink">Can't reach the server</h1>
          <p className="mt-2 text-sm text-muted">{error}. Start the backend in IntelliJ, then try again.</p>
          <button
            type="button"
            onClick={() => window.location.reload()}
            className="mt-5 h-11 cursor-pointer rounded-[10px] bg-ink px-5 font-semibold text-white"
          >
            Try again
          </button>
        </div>
      </div>
    );
  }

  if (!user) {
    return (
      <div className="mx-auto max-w-3xl p-10">
        <Skeleton rows={6} />
      </div>
    );
  }

  const isSupplier = hasAnyRole(user, ["SUPPLIER"]);
  const inSupplierPortal = pathname.startsWith("/supplier/");
  if (isSupplier && !inSupplierPortal) {
    return <Navigate to="/supplier/orders" replace />;
  }
  if (!isSupplier && inSupplierPortal) {
    return <Navigate to="/dashboard" replace />;
  }

  if (isSupplier) {
    return (
      <UserContext.Provider value={user}>
        <div className="min-h-screen bg-sand">
          <header className="flex flex-wrap items-center justify-between gap-4 border-b border-line bg-white px-6 py-4">
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-[10px] bg-amber font-display font-bold text-ink">
                EP
              </div>
              <div>
                <div className="font-display text-base font-semibold text-ink">Supplier portal</div>
                <div className="text-xs text-muted">Enterprise Procurement System</div>
              </div>
            </div>
            <nav aria-label="Supplier menu" className="flex items-center gap-2">
              <NavLink
                to="/supplier/orders"
                className={({ isActive }) =>
                  `inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-semibold no-underline ${
                    isActive ? "bg-ink text-white" : "text-ink hover:bg-sand"
                  }`
                }
              >
                My orders
                <MenuBadge count={supplierBadge.count} urgent={supplierBadge.urgent} />
              </NavLink>
              <NavLink
                to="/supplier/catalog"
                className={({ isActive }) =>
                  `rounded-lg px-3 py-2 text-sm font-semibold no-underline ${
                    isActive ? "bg-ink text-white" : "text-ink hover:bg-sand"
                  }`
                }
              >
                My catalog
              </NavLink>
            </nav>
            <UserSwitcher user={user} />
          </header>
          <main className="mx-auto max-w-7xl px-6 py-8">
            <Outlet />
          </main>
        </div>
      </UserContext.Provider>
    );
  }

  const section = navItemFor(pathname);
  const allowed = hasAnyRole(user, section?.roles);

  return (
    <UserContext.Provider value={user}>
      <div className="flex min-h-screen">
        <Sidebar user={user} counts={counts} poOnRequisitions={poOnRequisitions} />
        <main className="min-w-0 flex-1 px-8 pb-10 pt-6">
          <Topbar user={user} />
          <div key={pathname} className="fade-up mt-6">
            {allowed ? (
              <Outlet />
            ) : (
              <EmptyState
                title="You don't have access to this page"
                text={`${roleLabel(user)} users can't open ${section.label}. Sign out and use an account with access.`}
              />
            )}
          </div>
        </main>
      </div>
    </UserContext.Provider>
  );
}