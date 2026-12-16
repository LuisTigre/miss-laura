/** Temporary page body until each section is built. */
export default function Placeholder({ title, description, icon }: { title: string; description: string; icon: string }) {
  return (
    <div className="mx-auto max-w-3xl p-6">
      <div className="rounded-2xl border border-hud-border bg-card-bg p-8 text-center">
        <span className="material-symbols-outlined text-[40px] text-brand">{icon}</span>
        <h2 className="mt-3 font-display text-xl font-bold">{title}</h2>
        <p className="mt-2 text-sm text-text-dimmed">{description}</p>
      </div>
    </div>
  );
}
