import { useEffect, useRef, useState } from "react";
import { ChevronDown, LogOut } from "lucide-react";
import { clearAuthToken } from "../../api/client";
import { roleLabel } from "../../lib/roles";
import Avatar from "../ui/Avatar";

export default function UserSwitcher({ user }) {
  const [open, setOpen] = useState(false);
  const boxRef = useRef(null);

  // Close on a click outside the menu or on Esc
  useEffect(() => {
    if (!open) return;
    const onDown = (e) => {
      if (!boxRef.current?.contains(e.target)) setOpen(false);
    };
    const onKey = (e) => e.key === "Escape" && setOpen(false);
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  const signOut = () => {
    clearAuthToken();
    window.location.assign("/sign-in");
  };

  return (
    <div ref={boxRef} className="relative">
      <button
        type="button"
        onClick={() => setOpen((o) => !o)}
        aria-haspopup="menu"
        aria-expanded={open}
        className="flex h-11 cursor-pointer items-center gap-2.5 rounded-[10px] border border-line bg-white pl-1.5 pr-3 text-left transition-colors hover:border-amber"
      >
        <Avatar name={user.fullName} size={32} round />
        <span>
          <span className="block text-[13px] font-semibold text-text">{user.fullName}</span>
          <span className="block text-[11px] text-muted">{roleLabel(user)}</span>
        </span>
        <ChevronDown size={16} className="text-muted" aria-hidden="true" />
      </button>

      {open && (
        <div
          role="menu"
          className="fade-up absolute right-0 z-30 mt-2 w-72 rounded-2xl border border-line bg-white p-2 shadow-xl"
        >
          <div className="px-3 pb-1 pt-2 text-xs font-semibold uppercase tracking-wider text-muted">
            Account
          </div>
          <div className="px-3 py-2 text-sm text-muted">
            Signed in as {user.email}
          </div>
          <div className="my-1 border-t border-line-soft" />
          <button
            type="button"
            role="menuitem"
            onClick={signOut}
            className="flex w-full cursor-pointer items-center gap-3 rounded-[10px] px-3 py-2 text-sm text-danger hover:bg-sand"
          >
            <LogOut size={16} aria-hidden="true" />
            Sign out
          </button>
        </div>
      )}
    </div>
  );
}