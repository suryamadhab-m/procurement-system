// Buttons used everywhere. variant: primary | secondary | danger | accent | success
const VARIANTS = {
  primary: "bg-ink text-white hover:bg-ink-soft",
  secondary: "bg-white border border-line text-text hover:bg-sand",
  danger: "bg-white border border-line text-danger hover:bg-[#FBEFEC]",
  accent: "bg-amber text-ink hover:brightness-95",
  success: "bg-success text-white hover:brightness-110",
};

export default function Button({ variant = "primary", icon: Icon, loading = false, className = "", children, ...rest }) {
  return (
    <button
      {...rest}
      disabled={loading || rest.disabled}
      className={`inline-flex h-11 cursor-pointer items-center justify-center gap-2 rounded-xl px-4 text-sm font-semibold transition active:scale-[0.97] disabled:cursor-not-allowed disabled:opacity-50 ${VARIANTS[variant]} ${className}`}
    >
      {loading ? (
        <span className="h-4 w-4 animate-spin rounded-full border-2 border-current border-t-transparent" aria-hidden="true" />
      ) : (
        Icon && <Icon size={16} aria-hidden="true" />
      )}
      {children}
    </button>
  );
}