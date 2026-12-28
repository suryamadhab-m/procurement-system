import { Check, X } from "lucide-react";
import PageHeader from "../components/ui/PageHeader";
import { COMPLAINT_TEAMS, ROLE_GUIDE } from "../lib/roleGuide";

// "Roles & access": who does what, in one place.
export default function RolesAccess() {
  return (
    <div className="space-y-6">
      <PageHeader
        title="Roles & access"
        subtitle="Six roles. Every page and every API checks the role, so each person sees only what their job needs."
      />

      <div className="rounded-xl border border-line bg-white p-4 text-sm text-text">
        <b className="text-ink">The flow in one line:</b> Employee raises a request → Manager (level 1) → Procurement (level 2) →
        Finance (level 3, for ₹1 lakh or more) → the system creates the PO and emails the supplier → Supplier delivers and
        sends an invoice → Finance checks and pays it.
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        {ROLE_GUIDE.map((r) => (
          <section key={r.role} className="rounded-xl border border-line bg-white p-5">
            <h2 className="m-0 font-display text-lg font-bold text-ink">{r.title}</h2>
            <div className="text-xs text-muted">Demo: {r.demo}</div>
            <ul className="mt-3 list-none space-y-1.5 p-0 text-sm text-text">
              {r.can.map((item) => (
                <li key={item} className="flex gap-2">
                  <Check size={16} className="mt-0.5 shrink-0 text-success" aria-hidden="true" />
                  <span>{item}</span>
                </li>
              ))}
              {r.cannot.map((item) => (
                <li key={item} className="flex gap-2 text-muted">
                  <X size={16} className="mt-0.5 shrink-0" aria-hidden="true" />
                  <span>Cannot: {item}</span>
                </li>
              ))}
            </ul>
          </section>
        ))}
      </div>

      <div className="rounded-xl border border-line bg-white p-5">
        <h2 className="m-0 font-display text-lg font-bold text-ink">Who handles complaints</h2>
        <table className="mt-3 w-full max-w-xl border-collapse text-sm">
          <tbody>
            {COMPLAINT_TEAMS.map(([what, team]) => (
              <tr key={what} className="border-t border-line-soft">
                <td className="py-2 pr-4 text-text">{what}</td>
                <td className="py-2 font-semibold text-ink">{team}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
