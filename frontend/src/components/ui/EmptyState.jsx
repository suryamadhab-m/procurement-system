// Shown when a list has nothing to show, e.g. "No purchase orders yet".
export default function EmptyState({ title = "Nothing here yet", text, action }) {
  return (
    <div className="flex flex-col items-center px-4 py-10 text-center">
      <svg width="120" height="90" viewBox="0 0 120 90" aria-hidden="true">
        <ellipse cx="60" cy="80" rx="44" ry="6" fill="#EFE9DD" />
        <path d="M24 34 L60 20 L96 34 L60 48 Z" fill="#E2DACB" />
        <path d="M24 34 V64 L60 78 V48 Z" fill="#E9A23B" />
        <path d="M96 34 V64 L60 78 V48 Z" fill="#C98A2E" />
        <path d="M60 48 L72 58 L108 44 L96 34 Z" fill="#F5D9A8" />
      </svg>
      <h3 className="mt-3 font-display text-lg font-bold text-ink">{title}</h3>
      {text && <p className="mt-1 max-w-sm text-sm text-muted">{text}</p>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}