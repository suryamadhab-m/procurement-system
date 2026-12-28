// The roles from the database (table roles)
export const ROLE_ORDER = ["EMPLOYEE", "MANAGER", "PROCUREMENT_OFFICER", "FINANCE", "ADMIN", "SUPPLIER"];

export const ROLE_LABELS = {
  EMPLOYEE: "Employee",
  MANAGER: "Manager",
  PROCUREMENT_OFFICER: "Procurement Officer",
  FINANCE: "Finance",
  ADMIN: "Admin",
  SUPPLIER: "Supplier",
};

// One short line per role, shown on the sign-in cards
export const ROLE_HINTS = {
  EMPLOYEE: "Raises purchase requisitions",
  MANAGER: "Level 1 approval for the department",
  PROCUREMENT_OFFICER: "Level 2 review, suppliers and purchase orders",
  FINANCE: "Level 3 approval (1 lakh and above), invoices and payments",
  ADMIN: "Approves suppliers and exits, users and roles",
  SUPPLIER: "Fulfils orders, sends invoices, raises complaints",
};

// "Procurement Officer" for a user from GET /api/users
export function roleLabel(user) {
  const role = user?.roles?.[0];
  return ROLE_LABELS[role] ?? role ?? "";
}

// true when the user has at least one of the allowed roles (no list = everyone)
export function hasAnyRole(user, allowed) {
  if (!allowed) return true;
  return user?.roles?.some((r) => allowed.includes(r)) ?? false;
}

// Employees first, admin last, then by name
export function sortByRole(users) {
  const rank = (u) => {
    const i = ROLE_ORDER.indexOf(u.roles?.[0]);
    return i === -1 ? 99 : i;
  };
  return [...users].sort((a, b) => rank(a) - rank(b) || a.fullName.localeCompare(b.fullName));
}