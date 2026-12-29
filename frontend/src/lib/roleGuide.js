// Who does what in the system. Used by the "Roles & access" page; keep in step with docs/roles-and-permissions.md.
export const ROLE_GUIDE = [
  {
    role: "EMPLOYEE",
    title: "Employee",
    demo: "Rahul Sharma · rahul.sharma@demo.local",
    can: [
      "Raise purchase requisitions and follow their status",
      "Get notified when the order is dispatched and delivered",
      "Raise complaints (delivery, quality, other)",
    ],
    cannot: ["Approve requests", "See purchase orders, suppliers or payments"],
  },
  {
    role: "MANAGER",
    title: "Manager",
    demo: "Anita Rao · anita.rao@demo.local",
    can: [
      "Level 1 approval for requests from their own department",
      "Hand approvals to a colleague while on leave (delegation)",
      "See live orders and reports for their department",
      "Raise requisitions and complaints",
    ],
    cannot: ["Create purchase orders", "Manage suppliers or payments"],
  },
  {
    role: "PROCUREMENT_OFFICER",
    title: "Procurement Officer",
    demo: "Vikram Das · vikram.das@demo.local",
    can: [
      "Level 2 approval for every request",
      "Watch automatic POs; create a PO by hand when no supplier has stock",
      "Register suppliers, suspend or blacklist them, manage their catalogs",
      "Evaluate suppliers after delivery",
      "Handle delivery, quality and supplier-conduct complaints",
      "View invoices (read only)",
    ],
    cannot: ["Approve new suppliers (Admin)", "Approve or pay invoices (Finance)", "Open the audit log"],
  },
  {
    role: "FINANCE",
    title: "Finance",
    demo: "Neha Gupta · neha.gupta@demo.local",
    can: [
      "Level 3 approval: ₹1,00,000 or more, or when the budget is short (this triggers the automatic PO)",
      "Check supplier invoices against the PO and goods received, approve or reject them",
      "Record payments: NEFT, RTGS, IMPS or cheque, with reference and date",
      "Handle payment complaints",
      "Budgets, reports and the audit log",
    ],
    cannot: ["Create purchase orders", "Manage suppliers"],
  },
  {
    role: "ADMIN",
    title: "Admin",
    demo: "System Admin · admin@demo.local",
    can: [
      "Approve or reject newly registered suppliers; reactivate suppliers",
      "Approve or reject a supplier's request to end the partnership",
      "Manage users and roles",
      "Settings: supplier scoring weights, approval limits and deadlines, escalation on/off",
      "Receives approvals that pass their deadline (escalation)",
      "Handle portal and other complaints, and act on any complaint",
      "Everything Procurement and Finance can do, plus the audit log",
    ],
    cannot: ["Act as a supplier in the supplier portal"],
  },
  {
    role: "SUPPLIER",
    title: "Supplier",
    demo: "Sanjay Mohanty (Apex IT) · sales@apexit.demo.local",
    can: [
      "See only their own purchase orders: accept, start processing, dispatch, record deliveries",
      "Keep their catalog up to date: prices, stock, lead time",
      "Submit invoices after delivery and follow the payment",
      "Raise complaints (payment, delivery, portal)",
      "Ask to end the partnership",
    ],
    cannot: ["See any other supplier's data or the company's internal pages"],
  },
];

export const COMPLAINT_TEAMS = [
  ["Delivery, quality, supplier conduct", "Procurement"],
  ["Payment", "Finance"],
  ["Portal / app issue, other", "Admin"],
];
