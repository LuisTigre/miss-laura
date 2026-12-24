/**
 * A detail or form window. A bottom sheet on phones and a side panel from the md breakpoint.
 * Sheets stack: a detail opens a form on top of it, and closing the form goes back to the detail.
 * `level` raises each sheet above the one under it (0 = first). Rendered into <body> so a page's
 * overflow never clips it.
 */
import { useEffect, type ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { useMediaQuery } from '../../hooks/useMediaQuery';
import RoundAction from './RoundAction';
import { sheetZ } from './sheetStack';
import { t } from '../../i18n';

let openSheets = 0;
function useScrollLock() {
  useEffect(() => {
    openSheets += 1;
    document.body.style.overflow = 'hidden';
    return () => {
      openSheets -= 1;
      if (openSheets === 0) document.body.style.overflow = '';
    };
  }, []);
}

interface StackSheetProps {
  level?: number;
  title: ReactNode;
  subtitle?: ReactNode;
  /** Buttons shown before the close button. */
  actions?: ReactNode;
  onClose: () => void;
  children: ReactNode;
}

export default function StackSheet({ level = 0, title, subtitle, actions, onClose, children }: StackSheetProps) {
  useScrollLock();
  const desktop = useMediaQuery('(min-width: 768px)');

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  const header = (
    <>
      <div className="flex shrink-0 items-center gap-3 px-4 pb-3 pt-3">
        <div className="min-w-0 flex-1">
          <h2 className="truncate font-display text-[16px] font-bold leading-tight">{title}</h2>
          {subtitle && <p className="mt-0.5 truncate text-[12px] text-text-dimmed">{subtitle}</p>}
        </div>
        <div className="flex shrink-0 items-center gap-2">
          {actions}
          <RoundAction label={t('common.close')} onClick={onClose}>
            <span className="material-symbols-outlined text-[16px] leading-none">close</span>
          </RoundAction>
        </div>
      </div>
      <div className="mx-4 h-px shrink-0 bg-hud-border" />
    </>
  );

  return createPortal(
    <div
      className={`anim-fade-in fixed inset-0 flex bg-[var(--overlay)] ${desktop ? 'justify-end' : 'items-end'}`}
      style={{ zIndex: sheetZ(level) }}
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      {desktop ? (
        <div
          role="dialog"
          aria-modal="true"
          className="anim-side-in flex h-full w-[440px] max-w-full flex-col border-l border-hud-border bg-elevated text-text-main shadow-2xl"
        >
          {header}
          <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain pb-6">{children}</div>
        </div>
      ) : (
        <div
          role="dialog"
          aria-modal="true"
          className="anim-sheet-in mx-auto flex w-full max-w-[520px] flex-col rounded-t-[20px] border-t border-hud-border bg-elevated text-text-main shadow-[var(--shadow-sheet)]"
          // Each sheet up the stack is a little shorter, so the one below still shows behind it.
          style={{ maxHeight: `${Math.max(70, 92 - level * 4)}dvh` }}
        >
          <div className="mx-auto mt-2.5 h-1 w-9 shrink-0 rounded-full bg-hud-border" />
          {header}
          <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain pb-[max(env(safe-area-inset-bottom),20px)]">{children}</div>
        </div>
      )}
    </div>,
    document.body,
  );
}
