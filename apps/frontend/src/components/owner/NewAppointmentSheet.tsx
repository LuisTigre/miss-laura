import { useState } from 'react';
import { createAppointment, getClientPrices, listGroups, listServices, listStaff, searchClients } from '../../api/owner';
import { doesService } from '../../lib/staff';
import type { Client, OwnerAppointment, PaymentMode } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { useSlots } from '../../hooks/useSlots';
import { centsFromInput, formatMoney, inputFromCents } from '../../lib/money';
import { errorMessage } from '../../lib/errors';
import { dayKeyOf, formatDuration, todayKey, type DayKey } from '../../lib/time';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Segmented from '../ui/Segmented';
import Spinner from '../ui/Spinner';
import { inputClass } from '../ui/classes';
import SlotPicker from './SlotPicker';
import { t } from '../../i18n';

interface NewAppointmentSheetProps {
  /** A start picked on the calendar, ISO instant. */
  initialStart?: string;
  level?: number;
  onClose: () => void;
  onCreated: (appointment: OwnerAppointment) => void;
}

export default function NewAppointmentSheet({ initialStart, level = 0, onClose, onCreated }: NewAppointmentSheetProps) {
  const services = useAsync(async () => (await listServices()).filter((s) => s.active), 'services-active');
  const groups = useAsync(async () => (await listGroups()).filter((g) => g.active), 'owner-groups-active');
  const team = useAsync(async () => (await listStaff()).filter((s) => s.active), 'owner-staff-active');
  /** '' for the first one free. */
  const [staffId, setStaffId] = useState('');
  const [groupId, setGroupId] = useState<string | null>(null);
  const [serviceChoice, setServiceChoice] = useState<string | 'none' | null>(null);
  const [duration, setDuration] = useState<string | null>(null);
  const [day, setDay] = useState<DayKey>(initialStart ? dayKeyOf(initialStart) : todayKey());
  const [slot, setSlot] = useState<string | null>(initialStart ?? null);

  const [clientMode, setClientMode] = useState<'new' | 'existing'>('new');
  const [client, setClient] = useState<Client | null>(null);
  const [search, setSearch] = useState('');
  const [fullName, setFullName] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [notes, setNotes] = useState('');
  const [price, setPrice] = useState<string | null>(null);
  const [agreed, setAgreed] = useState('');
  const [paymentMode, setPaymentMode] = useState<PaymentMode | ''>('');

  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const matches = useAsync(() => searchClients(search.trim()), `client-search:${search.trim()}`);
  const clientId = clientMode === 'existing' ? (client?.id ?? null) : null;
  const clientPrices = useAsync(async () => (clientId ? await getClientPrices(clientId) : []), `client-prices:${clientId ?? 'none'}`);

  const groupList = groups.data ?? [];
  const group = groupList.find((g) => g.id === groupId) ?? groupList[0];
  const offered = (services.data ?? []).filter((s) => group?.services.some((r) => r.serviceId === s.id));
  const service = serviceChoice === 'none' ? undefined : (offered.find((s) => s.id === serviceChoice) ?? offered[0]);
  const groupRow = group?.services.find((r) => r.serviceId === service?.id);
  const clientPrice = clientPrices.data?.find((p) => p.serviceId === service?.id);
  const basePrice = service ? (clientPrice?.priceCents ?? groupRow?.priceCents ?? service.priceCents) : 0;
  const timeOnlyMinutes = group ? (group.rules.timeOnlyDurationMinutes ?? group.inherited.timeOnlyDurationMinutes) : 60;
  const minutes = service ? service.durationMinutes : Number(duration ?? timeOnlyMinutes);
  const staffOptions = (team.data ?? []).filter((s) => doesService(s, service?.id));
  const chosenStaff = staffOptions.some((s) => s.id === staffId) ? staffId : '';
  const staffPart = chosenStaff ? { staffId: chosenStaff } : {};
  const query = group
    ? service
      ? { groupId: group.id, serviceId: service.id, ...staffPart }
      : { groupId: group.id, durationMinutes: minutes, ...staffPart }
    : null;
  const slots = useSlots(query, day);

  const save = async () => {
    if (!group || !slot) return;
    if (!service && !(minutes >= 5)) return setError(t('o.giveTheAppointmentALength'));
    if (clientMode === 'new' && !fullName.trim()) return setError(t('o.pleaseEnterTheClientsName'));
    if (clientMode === 'existing' && !client) return setError(t('o.pleaseChooseAClient'));
    if (clientMode === 'new' && !phone.trim() && !email.trim()) return setError(t('o.pleaseAddAPhoneNumber'));
    setBusy(true);
    setError(null);
    try {
      const created = await createAppointment({
        groupId: group.id,
        ...(service ? { serviceId: service.id } : { durationMinutes: minutes }),
        startAt: slot,
        ...(clientMode === 'existing' && client
          ? { clientId: client.id }
          : { fullName: fullName.trim(), phone: phone.trim(), email: email.trim() }),
        notes: notes.trim(),
        ...(price !== null ? { priceCents: centsFromInput(price) } : {}),
        ...(agreed.trim() !== '' ? { agreedPriceCents: centsFromInput(agreed) } : {}),
        ...(paymentMode !== '' ? { paymentMode } : {}),
        ...staffPart,
      });
      onCreated(created);
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet level={level} title={t('o.newAppointment')} onClose={onClose}>
      <div className="space-y-5 px-4 pt-4">
        {(services.loading || groups.loading) && !services.data && <Spinner />}
        {services.error && <ErrorNotice message={services.error} onRetry={services.reload} />}
        {groups.error && <ErrorNotice message={groups.error} onRetry={groups.reload} />}
        {groups.data && groupList.length === 0 && (
          <p className="rounded-xl bg-hover px-4 py-3 text-[14px] text-text-dimmed">{t('o.addAGroupFirstGroups')}</p>
        )}

        {group && (
          <>
            {groupList.length > 1 && (
              <Field label={t('o.group')} hint={t('o.decidesTheCalendarAndThe')}>
                <select
                  className={inputClass}
                  value={group.id}
                  onChange={(e) => {
                    setGroupId(e.target.value);
                    setServiceChoice(null);
                    setDuration(null);
                    setPrice(null);
                    setSlot(initialStart ?? null);
                  }}
                >
                  {groupList.map((g) => (
                    <option key={g.id} value={g.id}>
                      {g.name}
                    </option>
                  ))}
                </select>
              </Field>
            )}

            <div>
              <SectionLabel className="mb-2">{t('o.service')}</SectionLabel>
              <div className="space-y-2">
                {offered.map((s) => {
                  const row = group.services.find((r) => r.serviceId === s.id);
                  return (
                    <button
                      key={s.id}
                      type="button"
                      aria-pressed={s.id === service?.id}
                      onClick={() => {
                        setServiceChoice(s.id);
                        setPrice(null);
                      }}
                      className={`flex w-full items-center gap-3 rounded-xl border px-3.5 py-2.5 text-left transition-colors ${
                        s.id === service?.id ? 'border-brand bg-brand/10' : 'border-hud-border bg-sunken hover:border-brand/60'
                      }`}
                    >
                      <span className="h-8 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: s.color }} aria-hidden />
                      <span className="min-w-0 flex-1">
                        <span className="block text-[15px] font-semibold">{s.name}</span>
                        <span className="block text-[12px] text-text-dimmed">
                          {formatDuration(s.durationMinutes)} · {formatMoney(row?.priceCents ?? s.priceCents, s.currency)}
                        </span>
                      </span>
                    </button>
                  );
                })}
                <button
                  type="button"
                  aria-pressed={!service}
                  onClick={() => {
                    setServiceChoice('none');
                    setPrice(null);
                  }}
                  className={`flex w-full items-center gap-3 rounded-xl border px-3.5 py-2.5 text-left transition-colors ${
                    !service ? 'border-brand bg-brand/10' : 'border-hud-border bg-sunken hover:border-brand/60'
                  }`}
                >
                  <span className="h-8 w-1.5 shrink-0 rounded-full bg-hud-border" aria-hidden />
                  <span className="min-w-0 flex-1">
                    <span className="block text-[15px] font-semibold">{t('o.noServiceYet')}</span>
                    <span className="block text-[12px] text-text-dimmed">{t('o.justATimeSlotOf')}</span>
                  </span>
                </button>
              </div>
              {!service && (
                <div className="mt-3">
                  <Field label={t('o.lengthMinutes')}>
                    <input className={inputClass} inputMode="numeric" value={duration ?? String(timeOnlyMinutes)} onChange={(e) => setDuration(e.target.value.replace(/\D/g, ''))} />
                  </Field>
                </div>
              )}
            </div>

            {staffOptions.length > 0 && (
              <Field label={t('o.with')} hint={t('o.theFirstOneFreeOr')}>
                <select className={inputClass} value={chosenStaff} onChange={(e) => { setStaffId(e.target.value); setSlot(null); }}>
                  <option value="">{t('o.firstOneFree')}</option>
                  {staffOptions.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name}
                    </option>
                  ))}
                </select>
              </Field>
            )}

            <div>
              <SectionLabel className="mb-2">{t('o.when')}</SectionLabel>
              <SlotPicker
                slots={slots}
                day={day}
                onDayChange={(d) => {
                  setDay(d);
                  setSlot(null);
                }}
                value={slot}
                onChange={setSlot}
                allowCustom
              />
            </div>

            <div>
              <SectionLabel className="mb-2">{t('o.client')}</SectionLabel>
              <Segmented
                label={t('o.client')}
                value={clientMode}
                onChange={setClientMode}
                options={[
                  { value: 'new', label: t('o.newClient') },
                  { value: 'existing', label: t('o.existing') },
                ]}
              />
              <div className="mt-3 space-y-3">
                {clientMode === 'new' ? (
                  <>
                    <Field label={t('o.fullName')}>
                      <input className={inputClass} value={fullName} onChange={(e) => setFullName(e.target.value)} autoComplete="off" />
                    </Field>
                    <Field label={t('o.phone')}>
                      <input className={inputClass} type="tel" inputMode="tel" value={phone} onChange={(e) => setPhone(e.target.value)} />
                    </Field>
                    <Field label="Email">
                      <input className={inputClass} type="email" inputMode="email" value={email} onChange={(e) => setEmail(e.target.value)} />
                    </Field>
                  </>
                ) : (
                  <>
                    <input
                      className={inputClass}
                      placeholder={t('o.searchByNamePhoneOr')}
                      value={search}
                      onChange={(e) => setSearch(e.target.value)}
                      aria-label={t('o.searchClients')}
                    />
                    <ul className="max-h-48 divide-y divide-hud-border overflow-y-auto rounded-xl border border-hud-border">
                      {(matches.data ?? []).slice(0, 30).map((c) => (
                        <li key={c.id}>
                          <button
                            type="button"
                            onClick={() => setClient(c)}
                            aria-pressed={client?.id === c.id}
                            className={`flex w-full items-center justify-between px-3.5 py-2.5 text-left ${client?.id === c.id ? 'bg-brand/10' : 'hover:bg-hover'}`}
                          >
                            <span className="min-w-0">
                              <span className="block truncate text-[14px] font-semibold">{c.fullName}</span>
                              <span className="block truncate text-[12px] text-text-dimmed">{c.phone ?? c.email}</span>
                            </span>
                            {client?.id === c.id && <span className="material-symbols-outlined text-brand">check</span>}
                          </button>
                        </li>
                      ))}
                      {matches.data?.length === 0 && <li className="px-3.5 py-3 text-[13px] text-text-dimmed">{t('o.noClientsFound')}</li>}
                    </ul>
                  </>
                )}
              </div>
            </div>

            <Field label={t('o.notes')}>
              <textarea className={`${inputClass} min-h-20 resize-none`} value={notes} onChange={(e) => setNotes(e.target.value)} maxLength={1000} />
            </Field>
            <Field label={t('o.price')} hint={clientPrice ? t('o.herOwnPriceForThis') : t('o.leaveAsIsForThe')}>
              <div className="relative">
                <input
                  className={`${inputClass} pr-12`}
                  inputMode="decimal"
                  value={price ?? inputFromCents(basePrice)}
                  onChange={(e) => setPrice(e.target.value)}
                />
                <span className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[14px] text-text-dimmed">{service?.currency ?? 'PLN'}</span>
              </div>
            </Field>

            <Field label={t('o.agreedPrice')} hint={t('o.optionalAPriceYouAgreed')}>
              <input className={inputClass} inputMode="decimal" value={agreed} placeholder={t('o.notSet')} onChange={(e) => setAgreed(e.target.value)} />
            </Field>
            <Field label={t('o.howShePays')} hint={t('o.cashOrTransferLetsYou')}>
              <select className={inputClass} value={paymentMode} onChange={(e) => setPaymentMode(e.target.value as PaymentMode | '')}>
                <option value="">{t('o.notSet')}</option>
                <option value="ONLINE">Online</option>
                <option value="MANUAL">{t('o.cashOrTransfer')}</option>
              </select>
            </Field>

            {error && (
              <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
                {error}
              </p>
            )}
            <Button block disabled={!slot || busy} onClick={save}>
              {busy ? t('o.saving') : slot ? t('o.addAppointment') : t('o.pickATime')}
            </Button>
          </>
        )}
      </div>
    </StackSheet>
  );
}
