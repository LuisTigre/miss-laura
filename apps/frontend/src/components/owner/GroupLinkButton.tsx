import { useEffect, useRef, useState } from 'react';
import type { BookingLink } from '../../api/types';
import { copyText } from '../../lib/clipboard';
import { linkUrl } from '../../lib/links';

/**
 * Copies a group's booking link in one tap, to paste into a chat with a client. With several links it first asks
 * which one. Personal links are left out: they belong to one client.
 */
export default function GroupLinkButton({ groupName, links }: { groupName: string; links: BookingLink[] }) {
  const [open, setOpen] = useState(false);
  const [copied, setCopied] = useState<string | null>(null);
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
    if (await copyText(linkUrl(link.slug))) {
      setCopied(link.id);
      setOpen(false);
      window.setTimeout(() => setCopied(null), 1800);
    }
  };

  if (links.length === 0) return null;

  return (
    <div ref={ref} className="relative">
      <button
        type="button"
        aria-label={links.length === 1 ? `Copy the booking link of ${groupName}` : `Copy a booking link of ${groupName}`}
        title={copied ? 'Copied' : 'Copy link'}
        aria-expanded={links.length > 1 ? open : undefined}
        onClick={() => (links.length === 1 ? copy(links[0]) : setOpen(!open))}
        className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full hover:bg-hover ${copied ? 'text-success' : 'text-brand'}`}
      >
        <span className="material-symbols-outlined text-[20px]">{copied ? 'check' : 'link'}</span>
      </button>
      {open && (
        <div
          role="menu"
          className="absolute right-0 top-10 z-20 max-h-72 w-64 overflow-y-auto rounded-xl border border-hud-border bg-elevated py-1 shadow-lg"
        >
          <p className="px-3.5 pb-1 pt-1.5 text-[11px] font-bold uppercase tracking-[1.5px] text-text-dimmed">Copy which link?</p>
          {links.map((link) => (
            <button
              key={link.id}
              type="button"
              role="menuitem"
              onClick={() => copy(link)}
              className="flex w-full items-center gap-2 px-3.5 py-2.5 text-left text-[14px] hover:bg-hover"
            >
              <span className="material-symbols-outlined text-[18px] text-text-dimmed">link</span>
              <span className="min-w-0 flex-1 truncate">{link.name}</span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
