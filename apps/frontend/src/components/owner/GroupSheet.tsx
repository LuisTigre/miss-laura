import { useEffect, useState } from 'react';
import { checkCalendarMove, createGroup, deleteGroup, listCalendars, listLinks, listServices, saveGroupServices, updateGroup } from '../../api/owner';
import type { BookingLink, DisplayStyle, Group, GroupServiceRow, MoveCheck, RuleSet } from '../../api/types';
import { EMPTY_RULES } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { centsFromInput, formatMoney, inputFromCents } from '../../lib/money';
import { formatDateLong, formatTime } from '../../lib/time';
import { confirmDialog } from '../Shared/confirmDialog';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import EmptyState from '../ui/EmptyState';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import StaffRuleField from './StaffRuleField';
import Segmented from '../ui/Segmented';
import Spinner from '../ui/Spinner';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';
import LinkRow from './LinkRow';
import LinkSheet from './LinkSheet';
import RulesEditor from './RulesEditor';

const COLORS = ['#a8578f', '#d8a0c8', '#e11d48', '#c2410c', '#d97706', '#16a34a', '#0891b2', '#2563eb', '#7c3aed'];

type Tab = 'details' | 'services' | 'flow' | 'form' | 'payments' | 'messages' | 'rules' | 'links';

interface Offer {
  offered: boolean;
  price: string;
  deposit: string;
}

/** Create or edit a client group: its calendar, services and prices, booking flow, rules and links. */
export default function GroupSheet({
  group,
  businessRules,
  onClose,
  onSaved,
}: {
  group?: Group;
  /** What a group inherits when it sets nothing. */
  businessRules: Group['inherited'];
  onClose: () => void;
  onSaved: () => void;
}) {
  const calendars = useAsync(listCalendars, 'owner-calendars');
  const services = useAsync(listServices, 'owner-services');
  const [tab, setTab] = useState<Tab>('details');
  const [name, setName] = useState(group?.name ?? '');
  const [description, setDescription] = useState(group?.description ?? '');
  const [color, setColor] = useState(group?.color ?? COLORS[0]);
  const [active, setActive] = useState(group?.active ?? true);
  const [calendarId, setCalendarId] = useState(group?.calendarId ?? '');
  const [rules, setRules] = useState<RuleSet>(group?.rules ?? EMPTY_RULES);
  const [displayStyle, setDisplayStyle] = useState<DisplayStyle>(group?.displayStyle ?? 'LIST');
  const [offers, setOffers] = useState<Record<string, Offer> | null>(null);
  const [move, setMove] = useState<MoveCheck | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [links, setLinks] = useState<BookingLink[] | null>(null);
  const [linksError, setLinksError] = useState<string | null>(null);
  const [showInactive, setShowInactive] = useState(false);
  const [editingLink, setEditingLink] = useState<BookingLink | 'new' | null>(null);

  const calendarList = (calendars.data ?? []).filter((c) => c.active || c.id === group?.calendarId);
  const catalog = (services.data ?? []).filter((s) => s.active || group?.services.some((r) => r.serviceId === s.id));

  useEffect(() => {
    if (!calendarId && calendars.data) {
      // Default a new group to the first calendar once the list arrives.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setCalendarId(calendars.data.find((c) => c.active)?.id ?? '');
    }
  }, [calendars.data, calendarId]);

  useEffect(() => {
    if (!services.data || offers) return;
    const rows = new Map((group?.services ?? []).map((r) => [r.serviceId, r]));
    // The catalog arrives asynchronously; build the editable rows once it is here.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setOffers(
      Object.fromEntries(
        services.data.map((s) => {
          const row = rows.get(s.id);
          return [
            s.id,
            {
              offered: row !== undefined,
              price: row?.priceCents != null ? inputFromCents(row.priceCents) : '',
              deposit: row?.depositCents != null ? inputFromCents(row.depositCents) : '',
            },
          ];
        }),
      ),
    );
  }, [services.data, offers, group]);

  useEffect(() => {
    if (!group || !calendarId || calendarId === group.calendarId) {
      // Nothing is moving, so there is nothing to check.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setMove(null);
      return;
    }
    let cancelled = false;
    checkCalendarMove(group.id, calendarId).then(
      (result) => !cancelled && setMove(result),
      (err) => !cancelled && setError(errorMessage(err)),
    );
    return () => {
      cancelled = true;
    };
  }, [group, calendarId]);

  const loadLinks = () => {
    if (!group) return;
    listLinks({ groupId: group.id, includeInactive: showInactive }).then(
      (result) => {
        setLinks(result.filter((l) => l.clientId === null));
        setLinksError(null);
      },
      (err) => setLinksError(errorMessage(err)),
    );
  };
  useEffect(() => {
    if (tab !== 'links' || !group) return;
    let cancelled = false;
    listLinks({ groupId: group.id, includeInactive: showInactive }).then(
      (result) => {
        if (cancelled) return;
        setLinks(result.filter((l) => l.clientId === null));
        setLinksError(null);
      },
      (err) => !cancelled && setLinksError(errorMessage(err)),
    );
    return () => {
      cancelled = true;
    };
  }, [tab, group, showInactive]);

  const offeredRows = (): GroupServiceRow[] =>
    Object.entries(offers ?? {})
      .filter(([, o]) => o.offered)
      .map(([serviceId, o]) => ({
        serviceId,
        priceCents: o.price.trim() === '' ? null : centsFromInput(o.price),
        depositCents: o.deposit.trim() === '' ? null : centsFromInput(o.deposit),
      }));

  const save = async () => {
    if (!name.trim()) return setError('Please give the group a name.');
    if (!calendarId) return setError('Choose the calendar this group books into.');
    if (move && move.overlaps.length > 0) return setError('Some upcoming appointments would overlap on the other calendar. Resolve them first.');
    if (group && move && move.upcomingCount > 0) {
      const target = calendarList.find((c) => c.id === calendarId)?.name ?? 'the other calendar';
      const ok = await confirmDialog({
        title: `Move to ${target}?`,
        message: `${move.upcomingCount} upcoming ${move.upcomingCount === 1 ? 'appointment' : 'appointments'} of this group will move to ${target}.`,
        confirmLabel: 'Move them',
        cancelLabel: 'Not now',
        danger: false,
      });
      if (!ok) return;
    }
    setBusy(true);
    setError(null);
    const input = { name: name.trim(), color, description: description.trim(), priority: group?.priority ?? 0, active, calendarId, rules, displayStyle };
    try {
      if (group) {
        if (offers) await saveGroupServices(group.id, offeredRows());
        await updateGroup(group.id, input);
      } else {
        const presetFree: RuleSet = { ...rules, defaultServiceId: null, serviceSelection: rules.serviceSelection === 'PRESET' ? null : rules.serviceSelection };
        const created = await createGroup({ ...input, rules: presetFree });
        const rows = offeredRows();
        if (rows.length > 0) await saveGroupServices(created.id, rows);
        if (rules.serviceSelection === 'PRESET' || rules.defaultServiceId) await updateGroup(created.id, input);
      }
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const remove = async () => {
    if (!group) return;
    setError(null);
    let linkCount = 0;
    try {
      linkCount = (await listLinks({ groupId: group.id, includeInactive: true })).length;
    } catch {
      // The count only words the warning; deleting still works without it.
    }
    const ok = await confirmDialog({
      title: `Delete ${group.name}?`,
      message: [
        linkCount > 0 ? `Its ${linkCount} booking ${linkCount === 1 ? 'link stops' : 'links stop'} working, personal links included.` : '',
        'Its services, prices and time slots are removed. Appointments already booked stay on the calendar, and its clients are left without a group.',
        'This cannot be undone.',
      ]
        .filter(Boolean)
        .join(' '),
      confirmLabel: 'Delete group',
    });
    if (!ok) return;
    setBusy(true);
    try {
      await deleteGroup(group.id);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const tabs: { value: Tab; label: string }[] = [
    { value: 'details', label: 'Details' },
    { value: 'services', label: 'Services' },
    { value: 'flow', label: 'Booking flow' },
    { value: 'form', label: 'Form' },
    { value: 'payments', label: 'Payments' },
    { value: 'messages', label: 'Emails' },
    { value: 'rules', label: 'Rules' },
    ...(group ? [{ value: 'links' as Tab, label: 'Links' }] : []),
  ];

  const offeredServices = catalog.filter((s) => offers?.[s.id]?.offered);
  const calendarName = calendarList.find((c) => c.id === calendarId)?.name;

  return (
    <StackSheet title={group ? 'Edit group' : 'New group'} subtitle={group?.name} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <div className="-mx-4 overflow-x-auto px-4">
          <Segmented label="Group sections" value={tab} options={tabs} onChange={setTab} />
        </div>

        {tab === 'details' && (
          <>
            <Field label="Name" hint="Clients never see this name unless you put it on a link.">
              <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} maxLength={120} autoFocus={!group} />
            </Field>
            <Field label="Description (only you see it)">
              <textarea className={`${inputClass} min-h-20 resize-none`} value={description} onChange={(e) => setDescription(e.target.value)} />
            </Field>
            {group && <StaffRuleField groupId={group.id} />}
            <Field label="Display style" hint="How this group's booking page shows its services.">
              <Segmented
                label="Display style"
                value={displayStyle}
                options={[
                  { value: 'LIST', label: 'List' },
                  { value: 'CATALOG', label: 'Catalog' },
                ]}
                onChange={(v) => setDisplayStyle(v as DisplayStyle)}
              />
              <p className="mt-2 text-[12px] text-text-dimmed">
                {displayStyle === 'LIST'
                  ? 'A simple list: name, length and price.'
                  : 'Cards with a photo, like an online shop. Tapping one opens its gallery, description, price and length. Add photos on the Services screen.'}
              </p>
            </Field>
            {move && move.overlaps.length === 0 && move.upcomingCount > 0 && (
              <p className="rounded-xl bg-hover px-3.5 py-2.5 text-[13px] text-text-dimmed">
                {move.upcomingCount} upcoming {move.upcomingCount === 1 ? 'appointment' : 'appointments'} will move to {calendarName}.
              </p>
            )}
            {move && move.overlaps.length > 0 && (
              <div role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-3 text-[13px] text-danger">
                <p className="font-semibold">These appointments would overlap on {calendarName}:</p>
                <ul className="mt-1.5 space-y-1">
                  {move.overlaps.map((o) => (
                    <li key={o.moving.id + o.existing.id}>
                      {o.moving.clientName} and {o.existing.clientName}, {formatDateLong(o.moving.startAt)} {formatTime(o.moving.startAt)}
                    </li>
                  ))}
                </ul>
                <p className="mt-1.5">Reschedule or cancel one of each pair, then move the group.</p>
              </div>
            )}
            <div>
              <SectionLabel className="mb-2">Color</SectionLabel>
              <div className="flex flex-wrap gap-2.5">
                {COLORS.map((c) => (
                  <button
                    key={c}
                    type="button"
                    aria-label={`Color ${c}`}
                    aria-pressed={c === color}
                    onClick={() => setColor(c)}
                    className={`h-8 w-8 rounded-full ring-offset-2 ring-offset-[var(--bg-elevated)] ${c === color ? 'ring-2 ring-text-main' : ''}`}
                    style={{ backgroundColor: c }}
                  />
                ))}
              </div>
            </div>
            <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
              <div>
                <div className="text-[14px] font-semibold">Accepting bookings</div>
                <div className="text-[12px] text-text-dimmed">Off stops every link of this group.</div>
              </div>
              <Toggle checked={active} onChange={setActive} label="Accepting bookings" />
            </div>
          </>
        )}

        {tab === 'services' && (
          <>
            <p className="text-[13px] text-text-dimmed">Tick what this group can book. A price here replaces the catalog price for this group only.</p>
            {services.loading && !services.data && <Spinner />}
            {services.error && <ErrorNotice message={services.error} onRetry={services.reload} />}
            {services.data && catalog.length === 0 && <EmptyState icon="content_cut" title="No services yet">Add a service on the Services screen first.</EmptyState>}
            <ul className="space-y-2">
              {catalog.map((s) => {
                const offer = offers?.[s.id];
                if (!offer) return null;
                const patch = (next: Partial<Offer>) => setOffers({ ...offers, [s.id]: { ...offer, ...next } });
                return (
                  <li key={s.id} className="rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
                    <label className="flex items-center gap-3">
                      <input type="checkbox" className="h-4 w-4 accent-[var(--brand)]" checked={offer.offered} onChange={(e) => patch({ offered: e.target.checked })} />
                      <span className="min-w-0 flex-1">
                        <span className="block truncate text-[14px] font-semibold">{s.name}</span>
                        <span className="block text-[12px] text-text-dimmed">
                          Catalog price {formatMoney(s.priceCents, s.currency)}
                        </span>
                      </span>
                    </label>
                    {offer.offered && (
                      <div className="mt-3 grid grid-cols-2 gap-3">
                        <Field label={`Price (${s.currency})`}>
                          <input className={inputClass} inputMode="decimal" value={offer.price} placeholder={inputFromCents(s.priceCents)} onChange={(e) => patch({ price: e.target.value })} />
                        </Field>
                        <Field label={`Deposit (${s.currency})`}>
                          <input className={inputClass} inputMode="decimal" value={offer.deposit} placeholder={inputFromCents(s.depositCents)} onChange={(e) => patch({ deposit: e.target.value })} />
                        </Field>
                      </div>
                    )}
                  </li>
                );
              })}
            </ul>
          </>
        )}

        {tab === 'flow' && (
          <RulesEditor
            part="flow"
            value={rules}
            inherited={businessRules}
            services={offeredServices}
            onChange={setRules}
          />
        )}
        {tab === 'form' && <RulesEditor part="form" value={rules} inherited={businessRules} onChange={setRules} />}
        {tab === 'payments' && <RulesEditor part="payments" value={rules} inherited={businessRules} onChange={setRules} />}
        {tab === 'messages' && <RulesEditor part="messages" value={rules} inherited={businessRules} onChange={setRules} />}
        {tab === 'rules' && <RulesEditor part="limits" value={rules} inherited={businessRules} onChange={setRules} />}

        {tab === 'links' && group && (
          <div className="-mx-4">
            <div className="flex items-center justify-between px-4 pb-2">
              <label className="flex items-center gap-2 text-[13px] font-semibold text-text-dimmed">
                <input type="checkbox" className="h-4 w-4 accent-[var(--brand)]" checked={showInactive} onChange={(e) => setShowInactive(e.target.checked)} />
                Show revoked and expired
              </label>
              <Button small variant="soft" onClick={() => setEditingLink('new')}>
                <span className="material-symbols-outlined text-[18px]">add</span>
                New link
              </Button>
            </div>
            {linksError && <ErrorNotice message={linksError} onRetry={loadLinks} />}
            {!links && !linksError && <Spinner />}
            {links && links.length === 0 && (
              <EmptyState icon="link" title="No links">
                A group needs a link before clients can book it.
              </EmptyState>
            )}
            <ul className="border-t border-hud-border">
              {(links ?? []).map((link) => (
                <LinkRow key={link.id} link={link} onOpen={() => setEditingLink(link)} />
              ))}
            </ul>
          </div>
        )}

        {tab !== 'links' && (
          <>
            {error && (
              <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
                {error}
              </p>
            )}
            <Button block disabled={busy || (move?.overlaps.length ?? 0) > 0} onClick={save}>
              {busy ? 'Saving…' : group ? 'Save group' : 'Create group'}
            </Button>
            {group && tab === 'details' && group.defaultGroup && (
              <p className="text-center text-[12px] text-text-dimmed">Default holds your hours, so it cannot be deleted.</p>
            )}
            {group && tab === 'details' && (
              <button
                type="button"
                onClick={remove}
                disabled={busy || group.defaultGroup}
                className="flex h-11 w-full items-center justify-center gap-1.5 rounded-xl text-[14px] font-semibold text-danger hover:bg-danger/10 disabled:opacity-50"
              >
                <span className="material-symbols-outlined text-[18px]">delete</span>
                Delete group
              </button>
            )}
          </>
        )}
      </div>

      {editingLink && group && (
        <LinkSheet
          link={editingLink === 'new' ? undefined : editingLink}
          group={group}
          services={services.data ?? []}
          onClose={() => setEditingLink(null)}
          onSaved={() => {
            setEditingLink(null);
            loadLinks();
          }}
        />
      )}
    </StackSheet>
  );
}
