import { useCallback, useState } from "react";
import { CheckCircle2, XCircle } from "lucide-react";
import { ToastContext } from "./toastContext";

// Wrap the whole app once (Step 21). Then any page can call useToast().
export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const show = useCallback((message, type = "success") => {
    const id = Date.now() + Math.random();
    setToasts((list) => [...list, { id, message, type }]);
    setTimeout(() => setToasts((list) => list.filter((t) => t.id !== id)), 2600);
  }, []);

  return (
    <ToastContext.Provider value={show}>
      {children}
      <div className="fixed bottom-6 right-6 z-50 flex flex-col gap-2" role="status" aria-live="polite">
        {toasts.map((t) => (
          <div key={t.id} className="fade-up flex items-center gap-3 rounded-xl bg-ink px-4 py-3 text-sm text-white shadow-xl">
            {t.type === "error" ? (
              <XCircle size={20} className="text-[#F28B7A]" aria-hidden="true" />
            ) : (
              <CheckCircle2 size={20} className="text-[#6FCF97]" aria-hidden="true" />
            )}
            {t.message}
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}