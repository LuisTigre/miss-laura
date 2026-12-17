import type { ReactNode } from 'react';

/** Round 30px icon button for a sheet header (edit, delete, close). */
export default function RoundAction({ label, onClick, danger = false, active = false, children }: {
  label: string;
  onClick?: () => void;
  danger?: boolean;
  active?: boolean;
  children: ReactNode;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-label={label}
      title={label}
      className={`flex h-[30px] w-[30px] shrink-0 items-center justify-center rounded-full transition-colors ${
        active
          ? 'bg-brand/15 text-brand hover:bg-brand/25'
          : danger
            ? 'bg-hover text-text-dimmed hover:text-danger'
            : 'bg-hover text-text-dimmed hover:text-text-main'
      }`}
    >
      {children}
    </button>
  );
}

/** Material symbol sized for a RoundAction. */
export function RoundIcon({ name }: { name: string }) {
  return <span className="material-symbols-outlined text-[16px] leading-none">{name}</span>;
}
