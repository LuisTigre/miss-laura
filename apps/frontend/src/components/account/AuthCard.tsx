import type { ReactNode } from 'react';
import LanguageSwitcher from '../ui/LanguageSwitcher';

/** The centred card of the pages someone reaches from an email: invitation, new password. */
export default function AuthCard({ icon, children }: { icon: string; children: ReactNode }) {
  return (
    <div className="relative flex min-h-dvh items-center justify-center bg-main-bg px-6 pb-12 pt-20 text-text-main">
      <div className="absolute right-4 top-4">
        <LanguageSwitcher />
      </div>
      <div className="w-full max-w-[420px] rounded-3xl border border-hud-border bg-card-bg p-7 shadow-sm">
        <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-brand/10 text-brand">
          <span className="material-symbols-outlined text-[28px]">{icon}</span>
        </div>
        {children}
      </div>
    </div>
  );
}
