import { useEffect, useState } from "react";
import { Navigate, Outlet, useLocation } from "react-router-dom";
import api, { errorMessage, unwrap } from "../../api/client";
import { navItemFor } from "../../lib/nav";
import { hasAnyRole, roleLabel } from "../../lib/roles";
import { UserContext } from "./userContext";
import Sidebar from "./Sidebar";
import Topbar from "./Topbar";
import Skeleton from "../ui/Skeleton";
import EmptyState from "../ui/EmptyState";

export default function Layout() {
  const userId = localStorage.getItem("userId");
  const [user, setUser] = useState(null);
  const [error, setError] = useState("");
  const [signedOut, setSignedOut] = useState(false);
  const { pathname } = useLocation();

  useEffect(() => {
    if (!userId) return;
    api
      .get(`/users/${userId}`)
      .then((res) => setUser(unwrap(res)))
      .catch((err) => {
        if ([400, 404].includes(err.response?.status)) {
          // The saved user no longer exists (for example after a database reset): pick again
          localStorage.removeItem("userId");
          setSignedOut(true);
        } else {
          setError(errorMessage(err));
        }
      });
  }, [userId]);

  if (!userId || signedOut) return <Navigate to="/sign-in" replace />;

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

  const section = navItemFor(pathname);
  const allowed = hasAnyRole(user, section?.roles);

  return (
    <UserContext.Provider value={user}>
      <div className="flex min-h-screen">
        <Sidebar user={user} />
        <main className="min-w-0 flex-1 px-8 pb-10 pt-6">
          <Topbar user={user} />
          <div key={pathname} className="fade-up mt-6">
            {allowed ? (
              <Outlet />
            ) : (
              <EmptyState
                title="You don't have access to this page"
                text={`${roleLabel(user)} users can't open ${section.label}. Use the menu at the top right to switch to another demo user.`}
              />
            )}
          </div>
        </main>
      </div>
    </UserContext.Provider>
  );
}