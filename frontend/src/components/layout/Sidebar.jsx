import { NavLink } from "react-router-dom";
import { NAV_ITEMS } from "../../lib/nav";
import { hasAnyRole } from "../../lib/roles";
import { badgeFor } from "../../lib/useSidebarCounts";
import MenuBadge from "./MenuBadge";
import Logo from "../ui/Logo";

// Indian fiscal year: April to March, e.g. "2026-27"
function fiscalYear() {
  const today = new Date();
  const start = today.getMonth() >= 3 ? today.getFullYear() : today.getFullYear() - 1;
  return `${start}-${String(start + 1).slice(2)}`;
}

export default function Sidebar({ user, counts, poOnRequisitions }) {
  const items = NAV_ITEMS.filter((item) => hasAnyRole(user, item.roles));

  return (
    <nav
      aria-label="Main menu"
      className="sticky top-0 flex h-screen w-60 shrink-0 flex-col gap-6 bg-ink px-4 py-6 text-[#C9D2E0]"
    >
      <div className="flex shrink-0 items-center gap-2.5 px-2">
        <Logo size={36} />
        <div>
          <div className="font-display text-base font-semibold text-white">Enterprise</div>
          <div className="text-xs text-[#9AA6B8]">Procurement System</div>
        </div>
      </div>

      {/* The menu scrolls inside the dark sidebar when it is taller than the screen (Admin has many items) */}
      <div className="-mx-1 flex min-h-0 flex-1 flex-col gap-1 overflow-y-auto px-1 [scrollbar-width:thin] [scrollbar-color:#2A3A55_transparent]">
        {items.map(({ path, label, icon: Icon }) => {
          const badge = counts ? badgeFor(path, counts, poOnRequisitions) : { count: 0 };
          return (
            <NavLink
              key={path}
              to={path}
              className={({ isActive }) =>
                `flex items-center gap-3 rounded-[10px] px-3 py-2.5 text-sm no-underline transition-colors ${
                  isActive ? "bg-ink-soft font-semibold text-amber" : "text-[#C9D2E0] hover:bg-ink-soft hover:text-white"
                }`
              }
            >
              <Icon size={18} aria-hidden="true" />
              {label}
              <MenuBadge count={badge.count} urgent={badge.urgent} />
            </NavLink>
          );
        })}
      </div>

      <div className="shrink-0 rounded-xl bg-[#16233A] p-3.5 text-xs leading-relaxed text-[#9AA6B8]">
        Fiscal year <b className="text-white">{fiscalYear()}</b>
        <br />
        Demo data only
      </div>
    </nav>
  );
}
