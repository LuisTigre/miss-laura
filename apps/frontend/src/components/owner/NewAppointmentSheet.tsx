import { useState } from 'react';
import { createAppointment, listServices, searchClients } from '../../api/owner';
import type { Client, OwnerAppointment } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { useSlots } from '../../hooks/useSlots';
import { centsFromInput, formatMoney, inputFromCents } from '../../lib/money';
import { errorMessage } from '../../lib/errors';
import { dayKeyOf, formatDuration, sameInstant, todayKey, type DayKey } from '../../lib/time';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Segmented from '../ui/Segmented';
import Spinner from '../ui/Spinner';
import { inputClass } from '../ui/classes';
import SlotPicker from './SlotPicker';

interface NewAppointmentSheetProps {
  /** A start picked on the calendar, ISO instant. */
  initialStart?: string;
  level?: number;
  onClose: () => void;
  onCreated: (appointment: OwnerAppointment) => void;
}

export default function NewAppointmentSheet({ initialStart, level = 0, onClose, onCreated }: NewAppointmentSheetProps) {
  const services = useAsync(async () => (await listServices()).filter((s) => s.active), 'services-active');
  const [serviceId, setServiceId] = useState<string | null>(null);
  const [day, setDay] = useState<DayKey>(initialStart ? dayKeyOf(initialStart) : todayKey());
  const [slot, setSlot] = useState<string | null>(initialStart ?? null);

  const [clientMode, setClientMode] = useState<'new' | 'existing'>('new');
  const [client, setClient] = useState<Client | null>(null);
  const [query, setQuery] = useState('');
  const [fullName, setFullName] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [notes, setNotes] = useState('');
  const [price, setPrice] = useState<string | null>(null);

  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const matches = useAsync(() => searchClients(query.trim()), `client-search:${query.trim()}`);

  const activeServices = services.data ?? [];
  const service = activeServices.find((s) => s.id === serviceId) ?? activeServices[0];
  // A time tapped on the calendar may not be one the rules offer (interval, hours, blocks): only an offered time can be booked.
  const slots = useSlots(service?.durationMinutes ?? 0, day);
  const offered = slot !== null && (slots.data ?? []).some((t) => sameInstant(t, slot));

  const save = async () => {
    if (!service || !slot || !offered) return;
    if (clientMode === 'new' && !fullName.trim()) return setError('Please enter the client\'s name.');
    if (clientMode === 'existing' && !client) return setError('Please choose a client.');
    if (clientMode === 'new' && !phone.trim() && !email.trim()) return setError('Please add a phone number or an email address.');
    setBusy(true);
    setError(null);
    try {
      const created = await createAppointment({
        serviceId: service.id,
        startAt: slot,
        ...(clientMode === 'existing' && client
          ? { clientId: client.id }
          : { fullName: fullName.trim(), phone: phone.trim(), email: email.trim() }),
        notes: notes.trim(),
        ...(price !== null ? { priceCents: centsFromInput(price) } : {}),
      });
      onCreated(created);
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet level={level} title="New appointment" onClose={onClose}>
      <div className="space-y-5 px-4 pt-4">
        {services.loading && !services.data && <Spinner />}
        {services.error && <ErrorNotice message={services.error} onRetry={services.reload} />}
        {services.data && activeServices.length === 0 && (
          <p className="rounded-xl bg-hover px-4 py-3 text-[14px] text-text-dimmed">Add a service first, then you can book it here.</p>
        )}

        {service && (
          <>
            <div>
              <SectionLabel className="mb-2">Service</SectionLabel>
              <div className="space-y-2">
                {activeServices.map((s) => (
                  <button
                    key={s.id}
                    type="button"
                    aria-pressed={s.id === service.id}
                    onClick={() => {
                      setServiceId(s.id);
                      setPrice(null);
                    }}
                    className={`flex w-full items-center gap-3 rounded-xl border px-3.5 py-2.5 text-left transition-colors ${
                      s.id === service.id ? 'border-brand bg-brand/10' : 'border-hud-border bg-sunken hover:border-brand/60'
                    }`}
                  >
                    <span className="h-8 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: s.color }} aria-hidden />
                    <span className="min-w-0 flex-1">
                      <span className="block text-[15px] font-semibold">{s.name}</span>
                      <span className="block text-[12px] text-text-dimmed">
                        {formatDuration(s.durationMinutes)} · {formatMoney(s.priceCents, s.currency)}
                      </span>
                    </span>
                  </button>
                ))}
              </div>
            </div>

            <div>
              <SectionLabel className="mb-2">When</SectionLabel>
              <SlotPicker
                slots={slots}
                day={day}
                onDayChange={(d) => {
                  setDay(d);
                  setSlot(null);
                }}
                value={slot}
                onChange={setSlot}
              />
            </div>

            <div>
              <SectionLabel className="mb-2">Client</SectionLabel>
              <Segmented
                label="Client"
                value={clientMode}
                onChange={setClientMode}
                options={[
                  { value: 'new', label: 'New client' },
                  { value: 'existing', label: 'Existing' },
                ]}
              />
              <div className="mt-3 space-y-3">
                {clientMode === 'new' ? (
                  <>
                    <Field label="Full name">
                      <input className={inputClass} value={fullName} onChange={(e) => setFullName(e.target.value)} autoComplete="off" />
                    </Field>
                    <Field label="Phone">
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
                      placeholder="Search by name, phone or email"
                      value={query}
                      onChange={(e) => setQuery(e.target.value)}
                      aria-label="Search clients"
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
                      {matches.data?.length === 0 && <li className="px-3.5 py-3 text-[13px] text-text-dimmed">No clients found.</li>}
                    </ul>
                  </>
                )}
              </div>
            </div>

            <Field label="Notes">
              <textarea className={`${inputClass} min-h-20 resize-none`} value={notes} onChange={(e) => setNotes(e.target.value)} maxLength={1000} />
            </Field>
            <Field label="Price" hint="Leave as is for the service price.">
              <div className="relative">
                <input
                  className={`${inputClass} pr-12`}
                  inputMode="decimal"
                  value={price ?? inputFromCents(service.priceCents)}
                  onChange={(e) => setPrice(e.target.value)}
                />
                <span className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[14px] text-text-dimmed">{service.currency}</span>
              </div>
            </Field>

            {error && (
              <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
                {error}
              </p>
            )}
            {slot && slots.data && !offered && (
              <p className="rounded-xl bg-hover px-3.5 py-2.5 text-[13px] text-text-dimmed">The time you tapped is not available. Please pick one of the times above.</p>
            )}
            <Button block disabled={!offered || busy} onClick={save}>
              {busy ? 'Saving…' : offered ? 'Add appointment' : 'Pick a time'}
            </Button>
          </>
        )}
      </div>
    </StackSheet>
  );
}
