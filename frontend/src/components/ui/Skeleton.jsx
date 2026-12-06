// Placeholder rows shown while a list is loading.
export default function Skeleton({ rows = 4 }) {
  return (
    <div className="flex flex-col gap-3 py-2" aria-label="Loading" role="status">
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="h-10 animate-pulse rounded-lg bg-line-soft" style={{ opacity: 1 - i * 0.15 }} />
      ))}
    </div>
  );
}