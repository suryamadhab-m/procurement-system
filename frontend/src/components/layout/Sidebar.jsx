import { NavLink } from "react-router-dom";
import { NAV_ITEMS } from "../../lib/nav";
import { hasAnyRole } from "../../lib/roles";
import { badgeFor } from "../../lib/useSidebarCounts";
import MenuBadge from "./MenuBadge";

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
      <div className="flex items-center gap-2.5 px-2">
        <div className="flex h-9 w-9 items-center justify-center rounded-[10px] bg-amber font-display font-bold text-ink">
          EP
        </div>
        <div>
          <div className="font-display text-base font-semibold text-white">Enterprise</div>
          <div className="text-xs text-[#9AA6B8]">Procurement System</div>
        </div>
      </div>

      <div className="flex flex-col gap-1">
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

      <div className="mt-auto rounded-xl bg-[#16233A] p-3.5 text-xs leading-relaxed text-[#9AA6B8]">
        Fiscal year <b className="text-white">{fiscalYear()}</b>
        <br />
        Demo data only
      </div>
    </nav>
  );
}
