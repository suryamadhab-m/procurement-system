
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { Search } from "lucide-react";
import UserSwitcher from "./UserSwitcher";
import NotificationBell from "./NotificationBell";

export default function Topbar({ user }) {
  const [query, setQuery] = useState("");
  const navigate = useNavigate();

  const today = new Date().toLocaleDateString("en-GB", {
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric",
  });

  const onSearch = (e) => {
    e.preventDefault();

    const q = query.trim().toUpperCase();
    if (!q) return;

    const page = q.startsWith("PO")
      ? "/purchase-orders"
      : "/requisitions";

    navigate(`${page}?q=${encodeURIComponent(q)}`);
    setQuery("");
  };

  return (
    <header className="flex flex-wrap items-center justify-between gap-4">
      <div className="text-sm text-muted">{today}</div>

      <div className="flex flex-wrap items-center gap-3">
        <form onSubmit={onSearch} role="search">
          <label className="flex h-11 w-64 items-center gap-2 rounded-[10px] border border-line bg-white px-3 focus-within:border-amber">
            <Search
              size={16}
              className="text-muted"
              aria-hidden="true"
            />

            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search PR or PO number"
              aria-label="Search PR or PO number"
              className="w-full border-0 bg-transparent text-sm outline-none"
            />
          </label>
        </form>

        {/* Dynamic notification bell */}
        <NotificationBell userId={user?.id} />

        <UserSwitcher user={user} />
      </div>
    </header>
  );
}
