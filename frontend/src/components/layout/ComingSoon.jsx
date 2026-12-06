import PageHeader from "../ui/PageHeader";
import EmptyState from "../ui/EmptyState";

// Each owner replaces their page file with the real screen.
export default function ComingSoon({ title, subtitle, owner }) {
  return (
    <>
      <PageHeader title={title} subtitle={subtitle} />
      <div className="mt-6 rounded-2xl border border-line bg-white">
        <EmptyState title="This screen is being built" text={`${owner} is building this page in Milestone 3.`} />
      </div>
    </>
  );
}