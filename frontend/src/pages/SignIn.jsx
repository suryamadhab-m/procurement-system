import { useEffect, useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { ArrowRight } from "lucide-react";
import api, { errorMessage, unwrap } from "../api/client";
import { ROLE_HINTS, roleLabel, sortByRole } from "../lib/roles";
import Avatar from "../components/ui/Avatar";
import Skeleton from "../components/ui/Skeleton";

// Milestone 3: pick a demo user. Milestone 4 replaces this with email + password (JWT).
export default function SignIn() {
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const navigate = useNavigate();
  const signedIn = Boolean(localStorage.getItem("userId"));

  useEffect(() => {
    if (signedIn) return;
    api
      .get("/users")
      .then((res) => setUsers(sortByRole(unwrap(res).filter((u) => u.isActive))))
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, [signedIn]);

  if (signedIn) return <Navigate to="/dashboard" replace />;

  const signInAs = (user) => {
    localStorage.setItem("userId", String(user.id));
    navigate("/dashboard");
  };

  return (
    <div className="flex min-h-screen">
      {/* Left: navy brand panel (hidden on small screens) */}
      <aside className="hidden w-[44%] flex-col justify-between bg-ink p-12 text-white lg:flex">
        <div className="flex items-center gap-2.5">
          <div className="flex h-10 w-10 items-center justify-center rounded-[10px] bg-amber font-display font-bold text-ink">
            EP
          </div>
          <div>
            <div className="font-display text-lg font-semibold">Enterprise</div>
            <div className="text-xs text-[#9AA6B8]">Procurement System</div>
          </div>
        </div>

        <div className="fade-up mb-150">
          <p className="m-0 text-xs uppercase tracking-[0.08em] text-amber">Vidzai Digital</p>
          <h1 className="mt-3 font-display text-4xl font-bold leading-tight">
            From requisition to delivery, in one place.
          </h1>
          <p className="mt-4 max-w-md text-[15px] leading-relaxed text-[#C9D2E0]">
            Raise requests, route approvals, issue purchase orders and track every rupee against the budget.
          </p>
          <svg width="320" height="200" viewBox="0 0 320 200" aria-hidden="true" className="mt-10">
            <ellipse cx="160" cy="188" rx="130" ry="8" fill="#1C2A40" />
            {/* requisition sheet */}
            <rect x="40" y="30" width="110" height="140" rx="10" fill="#F5F2EC" />
            <rect x="56" y="50" width="60" height="8" rx="4" fill="#0F1A2B" />
            <rect x="56" y="70" width="78" height="6" rx="3" fill="#E2DACB" />
            <rect x="56" y="84" width="70" height="6" rx="3" fill="#E2DACB" />
            <rect x="56" y="98" width="78" height="6" rx="3" fill="#E2DACB" />
            <circle cx="122" cy="142" r="16" fill="#2F7D4F" />
            <path d="M114 142 l6 6 l11 -12" stroke="#FFFFFF" strokeWidth="3" fill="none" strokeLinecap="round" strokeLinejoin="round" />
            {/* arrow */}
            <path d="M160 100 H196" stroke="#E9A23B" strokeWidth="3" strokeDasharray="6 6" strokeLinecap="round" />
            <path d="M192 92 l8 8 l-8 8" stroke="#E9A23B" strokeWidth="3" fill="none" strokeLinecap="round" strokeLinejoin="round" />
            {/* delivered box */}
            <path d="M212 80 L252 64 L292 80 L252 96 Z" fill="#F5D9A8" />
            <path d="M212 80 V140 L252 156 V96 Z" fill="#E9A23B" />
            <path d="M292 80 V140 L252 156 V96 Z" fill="#C98A2E" />
          </svg>
        </div>

        <p className="m-0 text-xs text-[#9AA6B8]">Demo data only · Milestone 3</p>
      </aside>

      {/* Right: demo user cards */}
      <main className="flex flex-1 items-center justify-center p-6 sm:p-12">
        <div className="w-full max-w-2xl">
          <h2 className="m-0 font-display text-3xl font-bold text-ink">Sign in</h2>
          <p className="mt-2 text-sm text-muted">
            Choose a demo user. Each one sees the screens their role allows.
          </p>

          <div className="mt-8">
            {loading && <Skeleton rows={5} />}

            {error && (
              <div className="rounded-xl border border-[#F2C7BD] bg-[#FBEDE9] p-4 text-sm text-danger">
                Could not load the demo users: {error}. Is the backend running on port 8080?
              </div>
            )}

            {!loading && !error && (
              <div className="grid gap-3 sm:grid-cols-2">
                {users.map((u, i) => (
                  <button
                    key={u.id}
                    type="button"
                    onClick={() => signInAs(u)}
                    className="lift fade-up group flex cursor-pointer items-center gap-3 rounded-2xl border border-line bg-white p-4 text-left hover:border-amber"
                    style={{ animationDelay: `${i * 60}ms` }}
                  >
                    <Avatar name={u.fullName} size={44} />
                    <span className="min-w-0 flex-1">
                      <span className="block font-semibold text-text">{u.fullName}</span>
                      <span className="block text-xs font-semibold uppercase tracking-wider text-amber-dark">
                        {roleLabel(u)}
                      </span>
                      <span className="mt-1 block text-xs text-muted">{ROLE_HINTS[u.roles?.[0]]}</span>
                      <span className="mt-1 block text-xs text-muted">
                        {u.department} · {u.employeeCode}
                      </span>
                    </span>
                    <ArrowRight size={18} className="text-muted transition-transform group-hover:translate-x-1 group-hover:text-ink" aria-hidden="true" />
                  </button>
                ))}
              </div>
            )}
          </div>

          <p className="mt-8 text-xs text-muted">
            Milestone 4 replaces these cards with email and password sign-in.
          </p>
        </div>
      </main>
    </div>
  );
}