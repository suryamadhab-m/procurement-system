import { createContext, useContext } from "react";

export const ToastContext = createContext(() => {});

// In any page: const toast = useToast(); toast("Approved"); or toast("Something failed", "error");
export function useToast() {
  return useContext(ToastContext);
}