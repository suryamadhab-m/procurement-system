import { useEffect } from "react";
import { createPortal } from "react-dom";
import { X } from "lucide-react";

// <Dialog open={open} title="Reject requisition" onClose={() => setOpen(false)} footer={<Button>…</Button>}>…</Dialog>
// Rendered on document.body (a portal), so it always covers the whole screen and is centred, even inside
// animated page content. Never taller than the screen: the title and footer stay put, the middle scrolls.
export default function Dialog({ open, title, onClose, children, footer, width = 520 }) {
  useEffect(() => {
    if (!open) return;
    const onKey = (e) => e.key === "Escape" && onClose?.();
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onClose]);

  if (!open) return null;

  return createPortal(
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-ink/40 p-4" onMouseDown={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onMouseDown={(e) => e.stopPropagation()}
        className="fade-up flex max-h-[calc(100vh-2rem)] w-full flex-col rounded-2xl bg-white shadow-2xl"
        style={{ maxWidth: width }}
      >
        <div className="flex shrink-0 items-center justify-between gap-4 px-6 pt-6">
          <h2 className="m-0 font-display text-xl font-bold text-ink">{title}</h2>
          <button
            type="button"
            aria-label="Close"
            onClick={onClose}
            className="flex h-9 w-9 shrink-0 cursor-pointer items-center justify-center rounded-lg text-muted hover:bg-sand"
          >
            <X size={18} />
          </button>
        </div>
        <div className="mt-4 min-h-0 flex-1 overflow-y-auto px-6 pb-6">{children}</div>
        {footer && (
          <div className="flex shrink-0 flex-wrap justify-end gap-2 border-t border-line-soft px-6 py-4">{footer}</div>
        )}
      </div>
    </div>,
    document.body
  );
}
