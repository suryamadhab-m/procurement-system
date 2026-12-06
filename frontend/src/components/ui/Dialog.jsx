import { useEffect } from "react";
import { X } from "lucide-react";

// <Dialog open={open} title="Reject requisition" onClose={() => setOpen(false)} footer={<Button>…</Button>}>…</Dialog>
export default function Dialog({ open, title, onClose, children, footer, width = 520 }) {
  useEffect(() => {
    if (!open) return;
    const onKey = (e) => e.key === "Escape" && onClose?.();
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-ink/40 p-4" onMouseDown={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onMouseDown={(e) => e.stopPropagation()}
        className="fade-up w-full rounded-2xl bg-white p-6 shadow-2xl"
        style={{ maxWidth: width }}
      >
        <div className="flex items-center justify-between gap-4">
          <h2 className="m-0 font-display text-xl font-bold text-ink">{title}</h2>
          <button
            type="button"
            aria-label="Close"
            onClick={onClose}
            className="flex h-9 w-9 cursor-pointer items-center justify-center rounded-lg text-muted hover:bg-sand"
          >
            <X size={18} />
          </button>
        </div>
        <div className="mt-4">{children}</div>
        {footer && <div className="mt-6 flex flex-wrap justify-end gap-2">{footer}</div>}
      </div>
    </div>
  );
}