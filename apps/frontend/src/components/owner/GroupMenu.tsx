import { useEffect, useRef, useState } from 'react';
import type { BookingLink } from '../../api/types';
import { copyText } from '../../lib/clipboard';
import { linkUrl } from '../../lib/links';
import { t } from '../../i18n';

/**
 * The "..." menu of a group row: copy one of its booking links (to paste into a chat with a client) or duplicate the
 * group. Personal links are left out: they belong to one client.
 */
export default function GroupMenu({ groupName, links, onDuplicate }: { groupName: string; links: BookingLink[]; onDuplicate: () => void }) {
  const [open, setOpen] = useState(false);
  const [copied, setCopied] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const close = (e: MouseEvent | KeyboardEvent) => {
      if (e instanceof KeyboardEvent ? e.key === 'Escape' : !ref.current?.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', close);
    document.addEventListener('keydown', close);
    return () => {
      document.removeEventListener('mousedown', close);
      document.removeEventListener('keydown', close);
    };
  }, [open]);

  const copy = async (link: BookingLink) => {
    setOpen(false);
    if (await copyText(linkUrl(link.slug))) {
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    }
  };

  const item = 'flex w-full items-center gap-2.5 px-3.5 py-2.5 text-left text-[14px] hover:bg-hover disabled:opacity-45 disabled:hover:bg-transparent';

  return (
    <div ref={ref} className="relative">
      <button
        type="button"
        aria-label={t('o.moreOptionsForGroupname', { groupName })}
        aria-expanded={open}
        title={copied ? t('o.linkCopied') : t('o.moreOptions')}
        onClick={() => setOpen(!open)}
        className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full hover:bg-hover ${copied ? 'text-success' : 'text-text-dimmed hover:text-text-main'}`}
      >
        <span className="material-symbols-outlined text-[20px]">{copied ? 'check' : 'more_horiz'}</span>
      </button>
      {open && (
        <div role="menu" className="absolute right-0 top-10 z-20 w-64 rounded-xl border border-hud-border bg-elevated py-1 shadow-lg">
          {links.length <= 1 ? (
            <button type="button" role="menuitem" disabled={links.length === 0} onClick={() => copy(links[0])} className={item}>
              <span className="material-symbols-outlined text-[18px] text-brand">link</span>
              {links.length === 0 ? t('o.noActiveLinkToCopy') : t('o.copyLink')}
            </button>
          ) : (
            <>
              <p className="px-3.5 pb-1 pt-1.5 text-[11px] font-bold uppercase tracking-[1.5px] text-text-dimmed">{t('o.copyLink')}</p>
              <div className="max-h-56 overflow-y-auto">
                {links.map((link) => (
                  <button key={link.id} type="button" role="menuitem" onClick={() => copy(link)} className={item}>
                    <span className="material-symbols-outlined text-[18px] text-brand">link</span>
                    <span className="min-w-0 flex-1 truncate">{link.name}</span>
                  </button>
                ))}
              </div>
            </>
          )}
          <div className="my-1 border-t border-hud-border" />
          <button
            type="button"
            role="menuitem"
            onClick={() => {
              setOpen(false);
              onDuplicate();
            }}
            className={item}
          >
            <span className="material-symbols-outlined text-[18px] text-text-dimmed">library_add</span>
            {t('o.duplicateGroup')}
          </button>
        </div>
      )}
    </div>
  );
}
