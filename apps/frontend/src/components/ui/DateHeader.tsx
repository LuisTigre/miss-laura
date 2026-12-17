/** Sticky day header above a group of rows. */
export default function DateHeader({ label }: { label: string }) {
  return (
    <div className="sticky top-0 z-10 bg-main-bg/90 px-4 py-1.5 backdrop-blur-md">
      <span className="text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{label}</span>
    </div>
  );
}
