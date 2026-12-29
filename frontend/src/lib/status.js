// Every status from the backend -> [label shown to users, badge background, badge text colour].
const STATUSES = {
  // Requisitions
  DRAFT: ["Draft", "#EFE9DD", "#4A4436"],
  SUBMITTED: ["Submitted", "#E3E8F0", "#26385A"],
  PENDING_MANAGER: ["Pending manager", "#FCEFD9", "#8A5410"],
  PENDING_PROCUREMENT: ["Pending procurement", "#FCEFD9", "#8A5410"],
  PENDING_FINANCE: ["Pending finance", "#FCEFD9", "#8A5410"],
  APPROVED: ["Approved", "#DCEFE3", "#14532D"],
  REJECTED: ["Rejected", "#F4DCD6", "#7A1F12"],
  RETURNED: ["Returned", "#E3E8F0", "#26385A"],
  CANCELLED: ["Cancelled", "#EFE9DD", "#4A4436"],
  CONVERTED_TO_PO: ["Converted to PO", "#0F1A2B", "#E9A23B"],

  // Purchase orders
  CREATED: ["Created", "#E3E8F0", "#26385A"],
  SENT: ["Sent", "#E3E8F0", "#26385A"],
  CONFIRMED: ["Accepted", "#E3E8F0", "#26385A"],
  PROCESSING: ["Processing", "#FCEFD9", "#8A5410"],
  DISPATCHED: ["Dispatched", "#E3E8F0", "#26385A"],
  PARTIALLY_DELIVERED: ["Partially delivered", "#FCEFD9", "#8A5410"],
  DELIVERED: ["Delivered", "#DCEFE3", "#14532D"],
  CLOSED: ["Closed", "#E5E7EB", "#1F2937"],

  // Approval steps
  WAITING: ["Waiting", "#EFE9DD", "#4A4436"],
  PENDING: ["Pending", "#FCEFD9", "#8A5410"],
  SKIPPED: ["Skipped", "#EFE9DD", "#4A4436"],
  ESCALATED: ["Escalated", "#F4DCD6", "#7A1F12"],

  // Suppliers
  ACTIVE: ["Active", "#DCEFE3", "#14532D"],
  PENDING_VERIFICATION: ["Waiting for admin approval", "#FCEFD9", "#8A5410"],
  SUSPENDED: ["Suspended", "#F4DCD6", "#7A1F12"],
  BLACKLISTED: ["Blacklisted", "#1B2433", "#FFFFFF"],
  INACTIVE: ["Partnership ended", "#E5E7EB", "#1F2937"],

  // Exit requests
  WITHDRAWN: ["Withdrawn", "#EFE9DD", "#4A4436"],

  // Complaints
  OPEN: ["Open", "#F4DCD6", "#7A1F12"],
  IN_PROGRESS: ["In progress", "#FCEFD9", "#8A5410"],
  RESOLVED: ["Resolved", "#DCEFE3", "#14532D"],

  // Invoices
  PAID: ["Paid", "#DCEFE3", "#14532D"],

  // Goods returns
  REQUESTED: ["Waiting for supplier", "#FCEFD9", "#8A5410"],
  ACCEPTED: ["Accepted", "#E3E8F0", "#26385A"],
  DISPUTED: ["Disputed", "#F4DCD6", "#7A1F12"],

  // Quotations (RFQ)
  AWARDED: ["Awarded", "#DCEFE3", "#14532D"],
  INVITED: ["Waiting for quote", "#FCEFD9", "#8A5410"],
  DECLINED: ["Declined", "#EFE9DD", "#4A4436"],
  LOST: ["Not selected", "#E5E7EB", "#1F2937"],
};

// statusInfo("PARTIALLY_DELIVERED") -> { label: "Partially delivered", bg: "#FCEFD9", fg: "#8A5410" }
export function statusInfo(code) {
  const s = STATUSES[code];
  if (!s) return { label: code ?? "—", bg: "#EFE9DD", fg: "#4A4436" };
  return { label: s[0], bg: s[1], fg: s[2] };
}