import { formatINR } from "../../lib/format";

// Use inside a Recharts chart: <Tooltip content={<ChartTooltip total={486150} />} cursor={{ fill: "#F5F2EC" }} />
export default function ChartTooltip({ active, payload, label, total }) {
  if (!active || !payload?.length) return null;
  const value = Number(payload[0].value);
  return (
    <div className="rounded-xl bg-ink px-3 py-2 text-sm text-white shadow-lg">
      <div className="font-semibold">{label ?? payload[0].name}</div>
      <div className="text-amber">{formatINR(value, 0)}</div>
      {total > 0 && <div className="text-xs text-white/70">{Math.round((value / total) * 100)}% of total</div>}
    </div>
  );
}