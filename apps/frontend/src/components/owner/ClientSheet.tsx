import { useEffect, useState } from 'react';
import { getClient, getClientPrices, listGroups, listLinks, listServices, saveClientPrices, saveClientRules, setClientBlocked, setClientGroup, updateClient } from '../../api/owner';
import type { BookingLink, Client, ClientPrice, ClientRules, EffectiveRules, Group, OwnerAppointment, OwnerService, RuleSet } from '../../api/types';
import { EMPTY_RULES } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { getBusinessRules } from '../../lib/businessRules';
import { centsFromInput, formatMoney, inputFromCents } from '../../lib/money';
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
import { MarketingConsent, ServicesDoneSummary, SurveyAnswersSummary } from './ClientActivity';
import ClientLoyalty from './ClientLoyalty';
import LinkRow from './LinkRow';
import LinkSheet from './LinkSheet';
import PersonalLinkSheet from './PersonalLinkSheet';
import RulesEditor from './RulesEditor';
import { confirmDialog } from '../Shared/confirmDialog';
import { t as tr } from '../../i18n';

export default function ClientSheet({ clientId, onClose, onChanged }: { clientId: string; onClose: () => void; onChanged: () => void }) {
  const detail = useAsync(() => getClient(clientId), `client:${clientId}`);
  const [selected, setSelected] = useState<OwnerAppointment | null>(null);

  return (
    <>
      <StackSheet title={detail.data?.client.fullName ?? tr('o.client')} subtitle={detail.data?.client.phone ?? undefined} onClose={onClose}>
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
    if (!fullName.trim()) return setError(tr('o.theNameCannotBeEmpty'));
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
      <Field label={tr('o.fullName')}>
        <input className={inputClass} value={fullName} onChange={(e) => touch(setFullName)(e.target.value)} />
      </Field>
      <div className="grid grid-cols-2 gap-3">
        <Field label={tr('o.phone')}>
          <input className={inputClass} type="tel" inputMode="tel" value={phone} onChange={(e) => touch(setPhone)(e.target.value)} />
        </Field>
        <Field label="Instagram">
          <input className={inputClass} value={instagram} onChange={(e) => touch(setInstagram)(e.target.value)} />
        </Field>
      </div>
      <Field label="Email">
        <input className={inputClass} type="email" inputMode="email" value={email} onChange={(e) => touch(setEmail)(e.target.value)} />
      </Field>
      <Field label={tr('o.notes')}>
        <textarea className={`${inputClass} min-h-20 resize-none`} value={notes} onChange={(e) => touch(setNotes)(e.target.value)} placeholder={tr('o.hairTypePreferencesAllergies')} />
      </Field>
      {error && (
        <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block disabled={busy || saved} onClick={save}>
        {busy ? tr('o.saving') : saved ? tr('o.saved') : tr('o.saveClient')}
      </Button>

      <MarketingConsent client={client} onChanged={onSaved} />

      <ClientLoyalty client={client} appointments={appointments} onChanged={onSaved} />

      <BookingAccess client={client} inheritedRules={inheritedRules} onSaved={onSaved} />

      <ServicesDoneSummary appointments={appointments} />

      <SurveyAnswersSummary appointments={appointments} />

      <div>
        <SectionLabel className="mb-1">{tr('o.history2')}{appointments.length})</SectionLabel>
        {appointments.length === 0 && <p className="py-3 text-[13px] text-text-dimmed">{tr('o.noAppointmentsYet')}</p>}
        <ul className="-mx-4">
          {appointments.map((a) => (
            <li key={a.id}>
              <button
                type="button"
                onClick={() => onOpenAppointment(a)}
                className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-2.5 text-left hover:bg-hover"
              >
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-[14px] font-semibold">
                    {a.servicesDone.length > 0 ? a.servicesDone.map((d) => d.name).join(', ') : (a.serviceName ?? tr('o.timeOnly'))}
                  </span>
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

/** What a client inherits for the survey: a group or the client level that says "no survey" ends the chain. */
function withSurveyOf(base: EffectiveRules, level: { surveyId?: string | null; noSurvey?: boolean | null } | undefined): EffectiveRules {
  if (!level) return base;
  if (level.noSurvey) return { ...base, surveyId: null };
  if (level.surveyId) return { ...base, surveyId: level.surveyId };
  return base;
}

interface PriceRow {
  price: string;
  deposit: string;
}

function priceRows(services: OwnerService[], prices: ClientPrice[]): Record<string, PriceRow> {
  const byService = new Map(prices.map((p) => [p.serviceId, p]));
  return Object.fromEntries(
    services.map((svc) => {
      const p = byService.get(svc.id);
      return [svc.id, { price: p ? inputFromCents(p.priceCents) : '', deposit: p?.depositCents != null ? inputFromCents(p.depositCents) : '' }];
    }),
  );
}

/** Her own price (and deposit) per service. A price here beats the group's, which beats the catalog's. */
function ClientPrices({ clientId, services }: { clientId: string; services: OwnerService[] }) {
  const loaded = useAsync(() => getClientPrices(clientId), `client-prices:${clientId}`);
  const [rows, setRows] = useState<Record<string, PriceRow> | null>(null);
  const [saved, setSaved] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (loaded.data && !rows) {
      const initial = priceRows(services, loaded.data);
      // Build the editable rows once her saved prices and the catalog are both here.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setRows(initial);
      setSaved(JSON.stringify(initial));
    }
  }, [loaded.data, services, rows]);

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (!rows) return <Spinner />;

  const dirty = JSON.stringify(rows) !== saved;
  const edit = (id: string, patch: Partial<PriceRow>) => setRows({ ...rows, [id]: { ...rows[id], ...patch } });
  const save = async () => {
    const prices: ClientPrice[] = services
      .filter((svc) => rows[svc.id]?.price.trim() !== '')
      .map((svc) => ({
        serviceId: svc.id,
        priceCents: centsFromInput(rows[svc.id].price),
        depositCents: rows[svc.id].deposit.trim() === '' ? null : centsFromInput(rows[svc.id].deposit),
      }));
    setBusy(true);
    setError(null);
    try {
      const result = await saveClientPrices(clientId, prices);
      const next = priceRows(services, result);
      setRows(next);
      setSaved(JSON.stringify(next));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <SectionLabel className="mb-2">{tr('o.herPrices')}</SectionLabel>
      <p className="mb-3 text-[12px] text-text-dimmed">
        {tr('o.aPriceHereBeatsThe')}
      </p>
      <ul className="space-y-2">
        {services.map((svc) => (
          <li key={svc.id} className="rounded-xl border border-hud-border bg-sunken p-3">
            <div className="mb-2 flex items-baseline justify-between gap-2">
              <span className="truncate text-[14px] font-semibold">{svc.name}</span>
              <span className="shrink-0 text-[12px] text-text-dimmed">{tr('o.catalog')}{' '}{formatMoney(svc.priceCents, svc.currency)}</span>
            </div>
            <div className="grid grid-cols-2 gap-2">
              <input
                aria-label={tr('o.herPriceForName', { name: svc.name })}
                className={inputClass}
                inputMode="decimal"
                placeholder={tr('o.herPrice')}
                value={rows[svc.id]?.price ?? ''}
                onChange={(e) => edit(svc.id, { price: e.target.value })}
              />
              <input
                aria-label={tr('o.herDepositForName', { name: svc.name })}
                className={inputClass}
                inputMode="decimal"
                placeholder={tr('o.herDeposit')}
                value={rows[svc.id]?.deposit ?? ''}
                onChange={(e) => edit(svc.id, { deposit: e.target.value })}
              />
            </div>
          </li>
        ))}
      </ul>
      {error && (
        <p role="alert" className="mt-2 rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block className="mt-3" variant="soft" disabled={busy || !dirty} onClick={save}>
        {busy ? tr('o.saving') : tr('o.saveHerPrices')}
      </Button>
    </div>
  );
}

function BookingAccess({ client, inheritedRules, onSaved }: { client: Client; inheritedRules: ClientRules; onSaved: () => void }) {
  const groups = useAsync(listGroups, 'owner-groups');
  const services = useAsync(listServices, 'owner-services');
  const business = useAsync(getBusinessRules, 'business-rules');
  const [groupId, setGroupId] = useState(client.groupId ?? '');
  const [blocked, setBlocked] = useState(client.bookingBlocked);
  const [rules, setRules] = useState<RuleSet>(toRuleSet(client.rules));
  const [deposit, setDeposit] = useState(client.rules.depositCents === null ? '' : inputFromCents(client.rules.depositCents));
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
  const groupBase: EffectiveRules | undefined = business.data && withSurveyOf({
    ...business.data,
    ...(chosenGroup ? (Object.fromEntries(Object.entries(chosenGroup.rules).filter(([, v]) => v !== null)) as Partial<EffectiveRules>) : {}),
  }, chosenGroup?.rules);
  const inherited: EffectiveRules | undefined = groupBase && withSurveyOf({
    ...groupBase,
    ...(Object.fromEntries(Object.entries(inheritedRules).filter(([, v]) => v !== null)) as Partial<EffectiveRules>),
  }, inheritedRules);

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
        title: tr('o.blockFullnameFromBookingOnline', { fullName: client.fullName }),
        message: tr('o.sheWillBeToldTo'),
        confirmLabel: tr('o.blockOnlineBooking'),
        cancelLabel: tr('o.notNow'),
      });
      if (!ok) return;
    }
    setBlocked(next);
    await run(async () => {
      await setClientBlocked(client.id, next);
      setLinkTick((t) => t + 1);
    });
  };

  const currentRules = (): ClientRules => ({
    showPrices: rules.showPrices,
    minNoticeMinutes: rules.minNoticeMinutes,
    maxAdvanceDays: rules.maxAdvanceDays,
    cancellationNoticeHours: rules.cancellationNoticeHours,
    serviceSelection: rules.serviceSelection,
    defaultServiceId: rules.defaultServiceId,
    depositCents: deposit.trim() === '' ? null : centsFromInput(deposit),
    askAgreedPrice: rules.askAgreedPrice,
    surveyId: rules.surveyId,
    noSurvey: rules.noSurvey,
    paymentModes: rules.paymentModes,
  });
  const rulesDirty = JSON.stringify(currentRules()) !== savedRules;
  const saveRules = () =>
    run(async () => {
      const body = currentRules();
      await saveClientRules(client.id, body);
      setSavedRules(JSON.stringify(body));
    });

  const linkGroup = (link: BookingLink) => groupList.find((g) => g.id === link.groupId);

  return (
    <div className="space-y-4">
      <SectionLabel>{tr('o.onlineBooking')}</SectionLabel>
      <Field label={tr('o.group')} hint={tr('o.aGroupDecidesHerServices')}>
        <select className={inputClass} value={groupId} disabled={busy} onChange={(e) => changeGroup(e.target.value)}>
          <option value="">{tr('o.noGroup')}</option>
          {groupList.map((g) => (
            <option key={g.id} value={g.id}>
              {g.name}
            </option>
          ))}
        </select>
      </Field>
      <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
        <div>
          <div className="text-[14px] font-semibold">{tr('o.blockedFromOnlineBooking')}</div>
          <div className="text-[12px] text-text-dimmed">{tr('o.sheIsAskedToContact')}</div>
        </div>
        <Toggle checked={blocked} onChange={changeBlocked} label={tr('o.blockedFromOnlineBooking')} />
      </div>

      <div className="-mx-4">
        <div className="flex items-center justify-between px-4 pb-2">
          <SectionLabel>{tr('o.personalLinks')}</SectionLabel>
          <Button small variant="soft" disabled={groupList.length === 0 || blocked} onClick={() => setOpenLink('new')}>
            <span className="material-symbols-outlined text-[18px]">add</span>
            {tr('o.newLink')}
          </Button>
        </div>
        {links && links.length === 0 && <p className="px-4 pb-2 text-[13px] text-text-dimmed">{tr('o.noPersonalLinksYet')}</p>}
        <ul className="border-t border-hud-border">
          {(links ?? []).map((link) => (
            <LinkRow key={link.id} link={link} onOpen={() => setOpenLink(link)} />
          ))}
        </ul>
      </div>

      {inherited && (
        <div>
          <SectionLabel className="mb-2">{tr('o.ownRulesForThisClient')}</SectionLabel>
          <p className="mb-3 text-[12px] text-text-dimmed">{tr('o.theseApplyWhenSheBooks')}</p>
          <div className="space-y-5">
            <RulesEditor part="flow" value={rules} inherited={inherited} services={(services.data ?? []).filter((s) => s.active)} hide={['timeOnlyDurationMinutes']} onChange={setRules} />
            <RulesEditor part="limits" value={rules} inherited={inherited} hide={['bufferMinutes']} onChange={setRules} />
            <RulesEditor part="form" value={rules} inherited={inherited} onChange={setRules} />
            <RulesEditor part="payments" value={rules} inherited={inherited} hide={['manualPaymentInstructions']} onChange={setRules} />
            <Field label={tr('o.herDeposit')} hint={tr('o.emptyEachServiceAsksIts')}>
              <input className={inputClass} inputMode="decimal" value={deposit} placeholder={tr('o.usualDeposit')} onChange={(e) => setDeposit(e.target.value)} />
            </Field>
          </div>
          <Button block className="mt-3" variant="soft" disabled={busy || !rulesDirty} onClick={saveRules}>
            {tr('o.saveRules')}
          </Button>
        </div>
      )}

      {services.data && <ClientPrices clientId={client.id} services={services.data.filter((svc) => svc.active)} />}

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
