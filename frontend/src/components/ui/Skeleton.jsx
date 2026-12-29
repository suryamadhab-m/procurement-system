// Placeholder rows shown while a list is loading (soft shimmer, see .shimmer in index.css).
export default function Skeleton({ rows = 4 }) {
  return (
    <div className="flex flex-col gap-3 py-2" aria-label="Loading" role="status">
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="shimmer h-10 rounded-lg" style={{ opacity: 1 - i * 0.15 }} />
      ))}
    </div>
  );
}

// A white card with shimmering rows, in place of a "Loading…" message.
export function LoadingCard({ label = "Loading", rows = 4 }) {
  return (
    <div className="rounded-xl border border-line bg-white p-6" role="status" aria-label={label}>
      <div className="shimmer mb-4 h-5 w-40 rounded" />
      <Skeleton rows={rows} />
    </div>
  );
}
