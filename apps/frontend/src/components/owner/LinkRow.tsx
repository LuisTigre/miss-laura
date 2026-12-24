import type { BookingLink } from '../../api/types';
import { LINK_STATUS_CLASS, LINK_STATUS_LABEL, linkUrl } from '../../lib/links';
import { formatDateShort } from '../../lib/time';
import CopyButton from '../ui/CopyButton';
import { t } from '../../i18n';

/** One booking link: its name, state, use and the actions that matter for sharing it. */
export default function LinkRow({ link, onOpen }: { link: BookingLink; onOpen: () => void }) {
  const inactive = link.status !== 'ACTIVE';
  return (
    <li className="border-b border-hud-border px-4 py-3">
      <button type="button" onClick={onOpen} className="flex w-full items-start gap-3 text-left">
        <span className={`min-w-0 flex-1 ${inactive ? 'opacity-70' : ''}`}>
          <span className="flex flex-wrap items-center gap-2">
            <span className="truncate text-[15px] font-semibold">{link.name}</span>
            <span className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${LINK_STATUS_CLASS[link.status]}`}>{LINK_STATUS_LABEL[link.status]}</span>
            {link.clientId && <span className="rounded-full bg-brand/15 px-2 py-0.5 text-[11px] font-bold text-brand">{t('o.personal')}</span>}
            {!link.clientId && link.listed && <span className="rounded-full bg-hover px-2 py-0.5 text-[11px] font-bold text-text-dimmed">{t('o.listed')}</span>}
          </span>
          <span className="mt-0.5 block truncate text-[12px] text-text-dimmed">/book/{link.slug}</span>
          <span className="mt-0.5 block text-[12px] text-text-dimmed">
            {link.maxBookings !== null
              ? t('count.bookingsOf', { used: link.bookingsCount, count: link.maxBookings })
              : t('count.booking', { count: link.bookingsCount })}
            {link.expiresAt &&
              ` · ${t(link.status === 'EXPIRED' ? 'o.linkExpired' : 'o.linkExpires', { date: formatDateShort(link.expiresAt) })}`}
            {link.note && ` · ${link.note}`}
          </span>
        </span>
        <span className="material-symbols-outlined mt-1 text-text-dimmed">chevron_right</span>
      </button>
      {link.status === 'ACTIVE' && (
        <div className="mt-2">
          <CopyButton text={linkUrl(link.slug)} label={t('o.copyLink')} />
        </div>
      )}
    </li>
  );
}
