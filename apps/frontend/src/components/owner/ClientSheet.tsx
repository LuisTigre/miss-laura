import { useEffect, useState } from 'react';
import { getClient, listGroups, listLinks, listServices, saveClientRules, setClientBlocked, setClientGroup, updateClient } from '../../api/owner';
import type { BookingLink, Client, ClientRules, EffectiveRules, Group, OwnerAppointment, RuleSet } from '../../api/types';
import { EMPTY_RULES } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { getBusinessRules } from '../../lib/businessRules';
import { formatDateShort, formatTime } from '../../lib/time';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Spinner from '../ui/Spinner';
import StatusPill from '../ui/StatusPill';
import { inputClass } from '../ui/classes';
import Toggle from '../ui/Toggle';
import AppointmentSheet from './AppointmentSheet';
import LinkRow from './LinkRow';
import LinkSheet from './LinkSheet';
import PersonalLinkSheet from './PersonalLinkSheet';
import RulesEditor from './RulesEditor';
import { confirmDialog } from '../Shared/confirmDialog';

export default function ClientSheet({ clientId, onClose, onChanged }: { clientId: string; onClose: () => void; onChanged: () => void }) {
  const detail = useAsync(() => getClient(clientId), `client:${clientId}`);
  const [selected, setSelected] = useState<OwnerAppointment | null>(null);

  return (
    <>
      <StackSheet title={detail.data?.client.fullName ?? 'Client'} subtitle={detail.data?.client.phone ?? undefined} onClose={onClose}>
        {detail.loading && !detail.data && <Spinner />}
        {detail.error && <ErrorNotice message={detail.error} onRetry={detail.reload} />}
        {detail.data && (
          <ClientBody
            key={detail.data.client.id}
            client={detail.data.client}
            appointments={detail.data.appointments}
            inheritedRules={detail.data.inheritedRules}
            onSaved={() => {
              detail.reload();
              onChanged();
            }}
            onOpenAppointment={setSelected}
          />
        )}
      </StackSheet>
      {selected && (
        <AppointmentSheet
          level={1}
          appointment={selected}
          onClose={() => setSelected(null)}
          onChanged={() => {
            detail.reload();
            onChanged();
          }}
        />
      )}
    </>
  );
}

function ClientBody({
  client,
  appointments,
  inheritedRules,
  onSaved,
  onOpenAppointment,
}: {
  client: Client;
  appointments: OwnerAppointment[];
  inheritedRules: ClientRules;
  onSaved: () => void;
  onOpenAppointment: (a: OwnerAppointment) => void;
}) {
  const [fullName, setFullName] = useState(client.fullName);
  const [phone, setPhone] = useState(client.phone ?? '');
  const [email, setEmail] = useState(client.email ?? '');
  const [instagram, setInstagram] = useState(client.instagram ?? '');
  const [notes, setNotes] = useState(client.notes ?? '');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);

  const save = async () => {
    if (!fullName.trim()) return setError('The name cannot be empty.');
    setBusy(true);
    setError(null);
    try {
      await updateClient(client.id, { fullName: fullName.trim(), phone: phone.trim() || null, email: email.trim() || null, instagram: instagram.trim() || null, notes: notes.trim() || null });
      setSaved(true);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const touch = <T,>(set: (v: T) => void) => (v: T) => {
    set(v);
    setSaved(false);
  };

  return (
    <div className="space-y-4 px-4 pt-4">
      <Field label="Full name">
        <input className={inputClass} value={fullName} onChange={(e) => touch(setFullName)(e.target.value)} />
      </Field>
      <div className="grid grid-cols-2 gap-3">
        <Field label="Phone">
          <input className={inputClass} type="tel" inputMode="tel" value={phone} onChange={(e) => touch(setPhone)(e.target.value)} />
        </Field>
        <Field label="Instagram">
          <input className={inputClass} value={instagram} onChange={(e) => touch(setInstagram)(e.target.value)} />
        </Field>
      </div>
      <Field label="Email">
        <input className={inputClass} type="email" inputMode="email" value={email} onChange={(e) => touch(setEmail)(e.target.value)} />
      </Field>
      <Field label="Notes">
        <textarea className={`${inputClass} min-h-20 resize-none`} value={notes} onChange={(e) => touch(setNotes)(e.target.value)} placeholder="Hair type, preferences, allergies..." />
      </Field>
      {error && (
        <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block disabled={busy || saved} onClick={save}>
        {busy ? 'Saving…' : saved ? 'Saved' : 'Save client'}
      </Button>

      <BookingAccess client={client} inheritedRules={inheritedRules} onSaved={onSaved} />

      <div>
        <SectionLabel className="mb-1">History ({appointments.length})</SectionLabel>
        {appointments.length === 0 && <p className="py-3 text-[13px] text-text-dimmed">No appointments yet.</p>}
        <ul className="-mx-4">
          {appointments.map((a) => (
            <li key={a.id}>
              <button
                type="button"
                onClick={() => onOpenAppointment(a)}
                className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-2.5 text-left hover:bg-hover"
              >
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-[14px] font-semibold">{a.serviceName ?? 'Time only'}</span>
                  <span className="block text-[12px] text-text-dimmed">
                    {formatDateShort(a.startAt)}, {formatTime(a.startAt)}
                  </span>
                </span>
                <StatusPill status={a.status} />
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}

function toRuleSet(rules: ClientRules): RuleSet {
  return { ...EMPTY_RULES, ...rules };
}

function BookingAccess({ client, inheritedRules, onSaved }: { client: Client; inheritedRules: ClientRules; onSaved: () => void }) {
  const groups = useAsync(listGroups, 'owner-groups');
  const services = useAsync(listServices, 'owner-services');
  const business = useAsync(getBusinessRules, 'business-rules');
  const [groupId, setGroupId] = useState(client.groupId ?? '');
  const [blocked, setBlocked] = useState(client.bookingBlocked);
  const [rules, setRules] = useState<RuleSet>(toRuleSet(client.rules));
  const [savedRules, setSavedRules] = useState(JSON.stringify(client.rules));
  const [links, setLinks] = useState<BookingLink[] | null>(null);
  const [linkTick, setLinkTick] = useState(0);
  const [openLink, setOpenLink] = useState<BookingLink | 'new' | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    listLinks({ clientId: client.id, includeInactive: true }).then(
      (result) => !cancelled && setLinks(result),
      (err) => !cancelled && setError(errorMessage(err)),
    );
    return () => {
      cancelled = true;
    };
  }, [client.id, linkTick]);

  const groupList: Group[] = groups.data ?? [];
  const chosenGroup = groupList.find((g) => g.id === groupId);
  const groupBase: EffectiveRules | undefined = business.data && {
    ...business.data,
    ...(chosenGroup ? (Object.fromEntries(Object.entries(chosenGroup.rules).filter(([, v]) => v !== null)) as Partial<EffectiveRules>) : {}),
  };
  const inherited: EffectiveRules | undefined = groupBase && {
    ...groupBase,
    ...(Object.fromEntries(Object.entries(inheritedRules).filter(([, v]) => v !== null)) as Partial<EffectiveRules>),
  };

  const run = async (action: () => Promise<unknown>) => {
    setBusy(true);
    setError(null);
    try {
      await action();
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const changeGroup = (next: string) => {
    setGroupId(next);
    void run(() => setClientGroup(client.id, next || null));
  };

  const changeBlocked = async (next: boolean) => {
    if (next) {
      const ok = await confirmDialog({
        title: `Block ${client.fullName} from booking online?`,
        message: 'She will be told to contact you, and her personal links stop working. Her existing appointments stay.',
        confirmLabel: 'Block online booking',
        cancelLabel: 'Not now',
      });
      if (!ok) return;
    }
    setBlocked(next);
    await run(async () => {
      await setClientBlocked(client.id, next);
      setLinkTick((t) => t + 1);
    });
  };

  const rulesDirty = JSON.stringify({ ...rules, bufferMinutes: undefined, timeOnlyDurationMinutes: undefined }) !== JSON.stringify({ ...toRuleSet(JSON.parse(savedRules)), bufferMinutes: undefined, timeOnlyDurationMinutes: undefined });
  const saveRules = () =>
    run(async () => {
      const body: ClientRules = {
        showPrices: rules.showPrices,
        minNoticeMinutes: rules.minNoticeMinutes,
        maxAdvanceDays: rules.maxAdvanceDays,
        cancellationNoticeHours: rules.cancellationNoticeHours,
        serviceSelection: rules.serviceSelection,
        defaultServiceId: rules.defaultServiceId,
      };
      await saveClientRules(client.id, body);
      setSavedRules(JSON.stringify(body));
    });

  const linkGroup = (link: BookingLink) => groupList.find((g) => g.id === link.groupId);

  return (
    <div className="space-y-4">
      <SectionLabel>Online booking</SectionLabel>
      <Field label="Group" hint="A group decides her services, prices and times when she books with a personal link.">
        <select className={inputClass} value={groupId} disabled={busy} onChange={(e) => changeGroup(e.target.value)}>
          <option value="">No group</option>
          {groupList.map((g) => (
            <option key={g.id} value={g.id}>
              {g.name}
            </option>
          ))}
        </select>
      </Field>
      <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
        <div>
          <div className="text-[14px] font-semibold">Blocked from online booking</div>
          <div className="text-[12px] text-text-dimmed">She is asked to contact you. You can still book her yourself.</div>
        </div>
        <Toggle checked={blocked} onChange={changeBlocked} label="Blocked from online booking" />
      </div>

      <div className="-mx-4">
        <div className="flex items-center justify-between px-4 pb-2">
          <SectionLabel>Personal links</SectionLabel>
          <Button small variant="soft" disabled={groupList.length === 0 || blocked} onClick={() => setOpenLink('new')}>
            <span className="material-symbols-outlined text-[18px]">add</span>
            New link
          </Button>
        </div>
        {links && links.length === 0 && <p className="px-4 pb-2 text-[13px] text-text-dimmed">No personal links yet.</p>}
        <ul className="border-t border-hud-border">
          {(links ?? []).map((link) => (
            <LinkRow key={link.id} link={link} onOpen={() => setOpenLink(link)} />
          ))}
        </ul>
      </div>

      {inherited && (
        <div>
          <SectionLabel className="mb-2">Own rules for this client</SectionLabel>
          <p className="mb-3 text-[12px] text-text-dimmed">These apply when she books with a personal link or you book her. An empty field follows her group.</p>
          <div className="space-y-5">
            <RulesEditor part="flow" value={rules} inherited={inherited} services={(services.data ?? []).filter((s) => s.active)} hide={['timeOnlyDurationMinutes']} onChange={setRules} />
            <RulesEditor part="limits" value={rules} inherited={inherited} hide={['bufferMinutes']} onChange={setRules} />
          </div>
          <Button block className="mt-3" variant="soft" disabled={busy || !rulesDirty} onClick={saveRules}>
            Save rules
          </Button>
        </div>
      )}

      {error && (
        <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}

      {openLink === 'new' && (
        <PersonalLinkSheet
          client={client}
          groups={groupList}
          services={services.data ?? []}
          level={1}
          onClose={() => setOpenLink(null)}
          onCreated={() => {
            setOpenLink(null);
            setLinkTick((t) => t + 1);
          }}
        />
      )}
      {openLink && openLink !== 'new' && linkGroup(openLink) && (
        <LinkSheet
          link={openLink}
          group={linkGroup(openLink)!}
          services={services.data ?? []}
          level={1}
          onClose={() => setOpenLink(null)}
          onSaved={() => {
            setOpenLink(null);
            setLinkTick((t) => t + 1);
          }}
        />
      )}
    </div>
  );
}
