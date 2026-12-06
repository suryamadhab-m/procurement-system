// ₹2,86,150.00 (Indian commas). Use decimals: 0 for whole rupees, e.g. on dashboard cards.
export function formatINR(value, decimals = 2) {
  const n = Number(value ?? 0);
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  }).format(n);
}

// Short form for charts: ₹2.86L (lakh) or ₹47.2K.
export function formatShortINR(value) {
  const n = Number(value ?? 0);
  if (n >= 100000) return "₹" + (n / 100000).toFixed(2) + "L";
  if (n >= 1000) return "₹" + (n / 1000).toFixed(1) + "K";
  return "₹" + n;
}

// 04 Dec 2026
export function formatDate(value) {
  if (!value) return "—";
  return new Date(value).toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" });
}

// 04 Dec 2026, 11:40
export function formatDateTime(value) {
  if (!value) return "—";
  const d = new Date(value);
  return formatDate(d) + ", " + d.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" });
}