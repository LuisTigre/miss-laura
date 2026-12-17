import type { ReactNode } from 'react';

export default function EmptyState({ icon, title, children }: { icon: string; title: string; children?: ReactNode }) {
  return (
    <div className="flex flex-col items-center px-6 py-12 text-center">
      <span className="material-symbols-outlined text-[36px] text-brand">{icon}</span>
      <p className="mt-3 font-display text-[15px] font-bold">{title}</p>
      {children && <div className="mt-1.5 max-w-xs text-[13px] text-text-dimmed">{children}</div>}
    </div>
  );
}
