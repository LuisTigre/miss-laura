import { useState } from 'react';
import { createLink, regenerateLink, revokeLink, updateLink, updateLinkAccess } from '../../api/owner';
import type { BookingLink, Group, OwnerService, RuleSet } from '../../api/types';
import { EMPTY_RULES } from '../../api/types';
import { errorMessage } from '../../lib/errors';
import { LINK_STATUS_CLASS, LINK_STATUS_LABEL, linkUrl } from '../../lib/links';
import { addDays, dayKeyOf, formatDateLong, instantAt, todayKey } from '../../lib/time';
import { confirmDialog } from '../Shared/confirmDialog';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import CopyButton from '../ui/CopyButton';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import StaffRuleField from './StaffRuleField';
import Segmented from '../ui/Segmented';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';
import RulesEditor from './RulesEditor';

type Tab = 'details' | 'flow' | 'form' | 'payments' | 'messages' | 'rules';

/** Create or edit a booking link, and (for a saved one) share, limit, regenerate or revoke it. */
export default function LinkSheet({
  link,
  group,
  services,
  level = 1,
  onClose,
  onSaved,
}: {
  link?: BookingLink;
  group: Group;
  /** The whole catalog; the sheet narrows it to what the group offers. */
  services: OwnerService[];
  level?: number;
  onClose: () => void;
  onSaved: () => void;
}) {
  const personal = link?.clientId != null;
  const groupServiceIds = new Set(group.services.map((s) => s.serviceId));
  const offered = services.filter((s) => s.active && groupServiceIds.has(s.id));

  const [tab, setTab] = useState<Tab>('details');
  const [name, setName] = useState(link?.name ?? '');
  const [slug, setSlug] = useState(link?.readableSlug ?? '');
  const [description, setDescription] = useState(link?.description ?? '');
  const [listed, setListed] = useState(link?.listed ?? false);
  const [active, setActive] = useState(link?.active ?? true);
  const [restricted, setRestricted] = useState<Set<string>>(new Set(link?.serviceIds ?? []));
  const [rules, setRules] = useState<RuleSet>(link?.rules ?? EMPTY_RULES);
  const [note, setNote] = useState(link?.note ?? '');
  const [expiry, setExpiry] = useState(link?.expiresAt ? dayKeyOf(link.expiresAt) : '');
  const [maxBookings, setMaxBookings] = useState(link?.maxBookings != null ? String(link.maxBookings) : '');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const inherited = link?.inherited ?? group.inherited;
  const groupEffective = {
    ...group.inherited,
    ...Object.fromEntries(Object.entries(group.rules).filter(([, v]) => v !== null)),
  } as typeof group.inherited;
  const rulesBase = link ? inherited : groupEffective;
  const presetChoices = restricted.size > 0 ? offered.filter((s) => restricted.has(s.id)) : offered;

  const toggleService = (id: string) => {
    const next = new Set(restricted);
    if (next.has(id)) next.delete(id);
    else next.add(id);
    setRestricted(next);
  };

  const run = async (action: () => Promise<unknown>) => {
    setBusy(true);
    setError(null);
    try {
      await action();
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const save = () => {
    if (!name.trim()) return setError('Please give the link a name.');
    const max = maxBookings.trim() === '' ? null : Number(maxBookings);
    if (max !== null && (!Number.isInteger(max) || max < 1)) return setError('The booking limit must be 1 or more.');
    return run(async () => {
      if (link) {
        await updateLink(link.id, {
          groupId: group.id,
          name: name.trim(),
          slug: slug.trim() || undefined,
          description: description.trim(),
          listed: personal ? false : listed,
          active,
          rules,
          serviceIds: [...restricted],
          note: note.trim(),
        });
        await updateLinkAccess(link.id, expiry ? instantAt(expiry, '23:59') : null, max);
      } else {
        const created = await createLink({
          groupId: group.id,
          name: name.trim(),
          slug: slug.trim() || undefined,
          description: description.trim(),
          listed,
          active,
          rules,
          serviceIds: [...restricted],
          note: note.trim(),
        });
        if (expiry || max !== null) await updateLinkAccess(created.id, expiry ? instantAt(expiry, '23:59') : null, max);
      }
    });
  };

  const revoke = async () => {
    if (!link) return;
    const ok = await confirmDialog({
      title: 'Revoke this link?',
      message: 'Anyone opening it will see that it is no longer active. Bookings already made stay as they are and can still be cancelled.',
      confirmLabel: 'Revoke',
      cancelLabel: 'Keep it',
    });
    if (ok) await run(() => revokeLink(link.id));
  };

  const regenerate = async () => {
    if (!link) return;
    const ok = await confirmDialog({
      title: 'Make a new address?',
      message: 'The current address stops working and a new one is created with the same settings. Send the new one to whoever needs it.',
      confirmLabel: 'Make new link',
      cancelLabel: 'Keep it',
      danger: false,
    });
    if (ok) await run(() => regenerateLink(link.id));
  };

  const tabs: { value: Tab; label: string }[] = personal
    ? [{ value: 'details', label: 'Details' }]
    : [
        { value: 'details', label: 'Details' },
        { value: 'flow', label: 'Booking flow' },
        { value: 'form', label: 'Form' },
        { value: 'payments', label: 'Payments' },
        { value: 'messages', label: 'Emails' },
        { value: 'rules', label: 'Rules' },
      ];

  return (
    <StackSheet
      level={level}
      title={link ? (personal ? 'Personal link' : 'Edit link') : 'New link'}
      subtitle={`${group.name}`}
      actions={link && <span className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${LINK_STATUS_CLASS[link.status]}`}>{LINK_STATUS_LABEL[link.status]}</span>}
      onClose={onClose}
    >
      <div className="space-y-4 px-4 pt-4">
        {tabs.length > 1 && (
          <div className="overflow-x-auto">
            <Segmented label="Link sections" value={tab} options={tabs} onChange={setTab} />
          </div>
        )}

        {tab === 'details' && (
          <>
            {link && (
              <div className="rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
                <div className="truncate text-[13px] font-semibold">{linkUrl(link.slug)}</div>
                <div className="mt-2 flex flex-wrap gap-2">
                  {link.status === 'ACTIVE' && <CopyButton text={linkUrl(link.slug)} label="Copy link" />}
                  <Button small variant="soft" disabled={busy} onClick={regenerate}>
                    <span className="material-symbols-outlined text-[16px] leading-none">autorenew</span>
                    Regenerate
                  </Button>
                  {link.status !== 'REVOKED' && (
                    <Button small variant="danger" disabled={busy} onClick={revoke}>
                      <span className="material-symbols-outlined text-[16px] leading-none">block</span>
                      Revoke
                    </Button>
                  )}
                </div>
                <p className="mt-2 text-[12px] text-text-dimmed">
                  {link.bookingsCount} {link.bookingsCount === 1 ? 'booking' : 'bookings'} so far
                  {link.revokedAt && ` · revoked ${formatDateLong(link.revokedAt)}`}
                </p>
              </div>
            )}

            <Field label="Name" hint="Shown to clients on the booking page.">
              <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} maxLength={120} autoFocus={!link} />
            </Field>
            {!personal && (
              <Field label="Address" hint="The readable part of the link. The server adds a random tail so it cannot be guessed.">
                <input className={inputClass} value={slug} onChange={(e) => setSlug(e.target.value)} maxLength={80} placeholder="made from the name" />
              </Field>
            )}
            {!personal && (
              <Field label="Description (shown to clients)">
                <textarea className={`${inputClass} min-h-20 resize-none`} value={description} onChange={(e) => setDescription(e.target.value)} />
              </Field>
            )}

            {!personal && (
              <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
                <div>
                  <div className="text-[14px] font-semibold">Listed on the booking page</div>
                  <div className="text-[12px] text-text-dimmed">Off: only people with the address can find it.</div>
                </div>
                <Toggle checked={listed} onChange={setListed} label="Listed on the booking page" />
              </div>
            )}
            <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
              <div>
                <div className="text-[14px] font-semibold">Switched on</div>
                <div className="text-[12px] text-text-dimmed">Off pauses the link without revoking it.</div>
              </div>
              <Toggle checked={active} onChange={setActive} label="Switched on" />
            </div>

            {!personal && offered.length > 0 && (
              <div>
                <SectionLabel className="mb-2">Services on this link</SectionLabel>
                <p className="mb-2 text-[12px] text-text-dimmed">None ticked means every service of the group.</p>
                <div className="space-y-1.5">
                  {offered.map((s) => (
                    <label key={s.id} className="flex items-center gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[14px] font-semibold">
                      <input type="checkbox" className="h-4 w-4 accent-[var(--brand)]" checked={restricted.has(s.id)} onChange={() => toggleService(s.id)} />
                      {s.name}
                    </label>
                  ))}
                </div>
              </div>
            )}

            {link && <StaffRuleField linkId={link.id} />}

            <div>
              <SectionLabel className="mb-2">Access</SectionLabel>
              <div className="grid grid-cols-2 gap-3">
                <Field label="Stops working after" hint="Empty: never expires.">
                  <input type="date" className={inputClass} value={expiry} min={addDays(todayKey(), 0)} onChange={(e) => setExpiry(e.target.value)} />
                </Field>
                <Field label="Booking limit" hint="Empty: no limit.">
                  <input className={inputClass} inputMode="numeric" value={maxBookings} onChange={(e) => setMaxBookings(e.target.value.replace(/\D/g, ''))} placeholder="no limit" />
                </Field>
              </div>
            </div>

            <Field label="Note (only you see it)">
              <input className={inputClass} value={note} onChange={(e) => setNote(e.target.value)} maxLength={200} placeholder="Sent to Ama on WhatsApp" />
            </Field>

            {personal && link && Object.keys(link.startTimes).length > 0 && (
              <div>
                <SectionLabel className="mb-2">Extra times for this client</SectionLabel>
                <ul className="space-y-1 text-[13px] text-text-dimmed">
                  {Object.entries(link.startTimes).map(([date, times]) => (
                    <li key={date}>
                      {date}: {times.map((t) => t.slice(0, 5)).join(', ')}
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </>
        )}

        {tab === 'flow' && <RulesEditor part="flow" value={rules} inherited={rulesBase} services={presetChoices} onChange={setRules} />}
        {tab === 'form' && <RulesEditor part="form" value={rules} inherited={rulesBase} onChange={setRules} />}
        {tab === 'payments' && <RulesEditor part="payments" value={rules} inherited={rulesBase} onChange={setRules} />}
        {tab === 'messages' && <RulesEditor part="messages" value={rules} inherited={rulesBase} onChange={setRules} />}
        {tab === 'rules' && <RulesEditor part="limits" value={rules} inherited={rulesBase} onChange={setRules} />}

        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy} onClick={save}>
          {busy ? 'Saving…' : link ? 'Save link' : 'Create link'}
        </Button>
      </div>
    </StackSheet>
  );
}
