// Initials in a coloured square or circle. The colour comes from the name,
// so each person always gets the same colour.
const COLOURS = [
  ["#0F1A2B", "#E9A23B"],
  ["#FCEFD9", "#8A5410"],
  ["#E3F1E8", "#2F7D4F"],
  ["#E6ECF5", "#1C2A40"],
  ["#F7E1DC", "#9A2A16"],
  ["#EFE9DD", "#5B6577"],
];

export default function Avatar({ name = "", size = 36, round = false }) {
  const initials = name
    .split(" ")
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => word[0].toUpperCase())
    .join("");

  let hash = 0;
  for (const ch of name) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  const [bg, fg] = COLOURS[hash % COLOURS.length];

  return (
    <span
      aria-hidden="true"
      className={`inline-flex shrink-0 items-center justify-center font-semibold ${round ? "rounded-full" : "rounded-[10px]"}`}
      style={{ width: size, height: size, background: bg, color: fg, fontSize: Math.round(size * 0.38) }}
    >
      {initials}
    </span>
  );
}