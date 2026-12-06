import { statusInfo } from "../../lib/status";

// Coloured pill for any backend status, e.g. <StatusBadge status="PARTIALLY_DELIVERED" />
export default function StatusBadge({ status }) {
  const { label, bg, fg } = statusInfo(status);
  return (
    <span className="whitespace-nowrap rounded-full px-2.5 py-0.5 text-xs font-semibold" style={{ background: bg, color: fg }}>
      {label}
    </span>
  );
}