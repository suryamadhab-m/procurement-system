// Row of filter buttons above a list. options: [{ value: "OPEN", label: "Open", count: 3 }]
export default function FilterChips({ options, value, onChange }) {
  return (
    <div className="flex flex-wrap gap-2" role="group" aria-label="Filter">
      {options.map((o) => {
        const on = o.value === value;
        return (
          <button
            key={o.value}
            type="button"
            aria-pressed={on}
            onClick={() => onChange(o.value)}
            className={`h-9 cursor-pointer rounded-full px-3.5 text-sm font-semibold transition ${
              on ? "bg-ink text-white" : "border border-line bg-white text-text hover:bg-sand"
            }`}
          >
            {o.label}
            {o.count !== undefined && <span className={on ? "text-white/70" : "text-muted"}> ({o.count})</span>}
          </button>
        );
      })}
    </div>
  );
}