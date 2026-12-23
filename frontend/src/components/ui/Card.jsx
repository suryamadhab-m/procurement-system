// White card with a thin border and the hover lift. Use dark for the navy highlight card.
export default function Card({ children, dark = false, lift = true, className = "", ...rest }) {
  const look = dark ? "bg-ink text-white" : "bg-white border border-line";
  return (
    <div className={`${look} rounded-2xl p-5 ${lift ? "lift" : ""} ${className}`} {...rest}>
      {children}
    </div>
  );
}