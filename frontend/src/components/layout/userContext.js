import { createContext, useContext } from "react";

export const UserContext = createContext(null);

// In any page: const me = useCurrentUser();  → me.id, me.fullName, me.roles, me.department
export function useCurrentUser() {
  return useContext(UserContext);
}