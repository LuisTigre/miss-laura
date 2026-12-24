/** The confirmation window that confirmDialog() shows. */
import { useEffect, useState } from 'react';
import { t } from '../../i18n';

export interface ConfirmOptions {
  title: string;
  message?: string;
  confirmLabel?: string;
  cancelLabel?: string;
  /** Red confirm button, for cancelling or deleting. Default true. */
  danger?: boolean;
}

export default function ConfirmWindow({
  title,
  message,
  confirmLabel = t('common.delete'),
  cancelLabel = t('common.cancel'),
  danger = true,
  onDone,
}: ConfirmOptions & { onDone: (ok: boolean) => void }) {
  const [closing, setClosing] = useState(false);
  const finish = (ok: boolean) => {
    if (closing) return;
    setClosing(true);
    window.setTimeout(() => onDone(ok), 120);
  };

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.stopPropagation();
        finish(false);
      }
    };
    window.addEventListener('keydown', onKey, true);
    return () => window.removeEventListener('keydown', onKey, true);
  });

  return (
    <div
      role="alertdialog"
      aria-modal="true"
      aria-label={title}
      className={`fixed inset-0 z-[1000] flex items-end justify-center bg-[var(--overlay)] transition-opacity duration-150 md:items-center ${closing ? 'opacity-0' : 'anim-fade-in opacity-100'}`}
      onClick={(e) => {
        if (e.target === e.currentTarget) finish(false);
      }}
    >
      <div className="anim-sheet-in w-full rounded-t-3xl border border-hud-border bg-elevated px-5 pb-[max(env(safe-area-inset-bottom),20px)] pt-3 text-text-main shadow-2xl md:w-[400px] md:rounded-2xl md:pb-5 md:pt-6">
        <div className="mx-auto mb-4 h-1 w-10 rounded-full bg-hud-border md:hidden" />
        <div className="flex items-start gap-3">
          {danger && (
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-danger/10 text-danger">
              <span className="material-symbols-outlined text-[20px] leading-none">warning</span>
            </span>
          )}
          <div className="min-w-0 pt-0.5">
            <h2 className="break-words font-display text-[16px] font-bold leading-snug">{title}</h2>
            {message && <p className="mt-1.5 text-[13px] leading-relaxed text-text-dimmed">{message}</p>}
          </div>
        </div>
        <div className="mt-6 grid grid-cols-2 gap-3">
          <button
            type="button"
            onClick={() => finish(false)}
            className="h-11 rounded-xl bg-hover text-[14px] font-semibold text-text-main transition-colors hover:bg-hud-border"
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            autoFocus
            onClick={() => finish(true)}
            className={`h-11 rounded-xl text-[14px] font-bold transition-opacity hover:opacity-90 ${danger ? 'bg-danger text-white' : 'bg-brand text-on-brand'}`}
          >
            {confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
