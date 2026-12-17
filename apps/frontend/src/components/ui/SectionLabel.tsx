import type { ReactNode } from 'react';

/** Small uppercase label for a group of rows inside a sheet or page. */
export default function SectionLabel({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <div className={`text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed ${className}`}>{children}</div>;
}
