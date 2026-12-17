import type { ReactNode } from 'react';
import { labelClass } from './classes';

export default function Field({ label, hint, children }: { label: string; hint?: string; children: ReactNode }) {
  return (
    <label className="block">
      <span className={labelClass}>{label}</span>
      {children}
      {hint && <span className="mt-1 block text-[12px] text-text-dimmed">{hint}</span>}
    </label>
  );
}
