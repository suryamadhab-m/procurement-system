// The small number on a menu item. Red = waiting for you, amber = new updates.
export default function MenuBadge({ count, urgent }) {
  if (!count) return null;
  const text = count > 99 ? "99+" : String(count);
  return (
    <span
      key={text}
      className={`badge-pop ml-auto inline-flex min-w-[22px] items-center justify-center rounded-full px-1.5 py-0.5 text-xs font-bold leading-none ${
        urgent ? "bg-[#D93F2B] text-white" : "bg-amber text-ink"
      }`}
    >
      {text}
      <span className="sr-only">{urgent ? " waiting for you" : " new updates"}</span>
    </span>
  );
}
