import { useMemo, useState } from 'react';
import { applyServiceLength, attachService, editServicePrice, listGroups, listServices, removeService } from '../../api/owner';
import type { LengthOffer, OwnerAppointment, ServicesChange } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { centsFromInput, formatMoney, inputFromCents } from '../../lib/money';
import { formatDuration, formatTime } from '../../lib/time';
import { confirmDialog } from '../Shared/confirmDialog';
import Button from '../ui/Button';
import SectionLabel from '../ui/SectionLabel';
import { inputClass } from '../ui/classes';

interface AppointmentServicesProps {
  appointment: OwnerAppointment;
  onUpdated: (appointment: OwnerAppointment) => void;
}

/** The services actually done at this appointment, with their prices. The booked service is only what she chose online. */
export default function AppointmentServices({ appointment, onUpdated }: AppointmentServicesProps) {
  const services = useAsync(listServices, 'owner-services');
  const groups = useAsync(listGroups, 'owner-groups');
  const [serviceId, setServiceId] = useState('');
  const [price, setPrice] = useState('');
  const [prices, setPrices] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const done = appointment.servicesDone;
  const choices = useMemo(() => {
    const group = groups.data?.find((g) => g.id === appointment.groupId);
    const inGroup = new Set(group?.services.map((s) => s.serviceId));
    const active = (services.data ?? []).filter((s) => s.active && !done.some((d) => d.serviceId === s.id));
    return group && inGroup.size > 0 ? active.filter((s) => inGroup.has(s.id)) : active;
  }, [services.data, groups.data, appointment.groupId, done]);

  const offeredPrice = (id: string): number | null => {
    const catalog = services.data?.find((s) => s.id === id);
    if (!catalog) return null;
    const row = groups.data?.find((g) => g.id === appointment.groupId)?.services.find((s) => s.serviceId === id);
    return row?.priceCents ?? catalog.priceCents;
  };

  const choose = (id: string) => {
    setServiceId(id);
    const cents = id ? offeredPrice(id) : null;
    setPrice(cents === null ? '' : inputFromCents(cents));
  };

  const offerLength = async (offer: LengthOffer) => {
    const length = formatDuration(offer.durationMinutes);
    if (!offer.fits) {
      const names = offer.overlaps.map((o) => `${o.clientName} at ${formatTime(o.startAt)}`).join(', ');
      await confirmDialog({
        title: 'The services need more time than is free',
        message: `Together they take ${length}, which would run into ${names || 'another booking or time off'}. The appointment keeps its length. Move that first if you want to extend it.`,
        confirmLabel: 'OK',
        cancelLabel: 'Close',
        danger: false,
      });
      return;
    }
    const ok = await confirmDialog({
      title: 'Change the length of this appointment?',
      message: `The services together take ${length}. It would now end at ${formatTime(offer.endAt)} instead of ${formatTime(appointment.endAt)}, and the calendar changes with it.`,
      confirmLabel: 'Change length',
      cancelLabel: 'Keep as it is',
      danger: false,
    });
    if (ok) onUpdated(await applyServiceLength(appointment.id));
  };

  const run = async (action: () => Promise<ServicesChange>) => {
    setBusy(true);
    setError(null);
    try {
      const change = await action();
      onUpdated(change.appointment);
      setPrices({});
      if (change.lengthOffer) await offerLength(change.lengthOffer);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const add = (id: string, cents?: number) => run(() => attachService(appointment.id, id, cents));
  const bookedMissing = appointment.serviceId !== null && !done.some((d) => d.serviceId === appointment.serviceId);
  const total = done.reduce((sum, d) => sum + d.priceCents, 0);

  return (
    <section aria-label="Services done" className="mt-5">
      <SectionLabel className="mb-1.5">Services done</SectionLabel>
      {done.length === 0 && <p className="mb-2 text-[13px] text-text-dimmed">Nothing recorded yet. Add what you did so the client history and the price are right.</p>}
      {done.length > 0 && (
        <ul className="mb-2 divide-y divide-hud-border rounded-xl border border-hud-border bg-card-bg">
          {done.map((d) => {
            const value = prices[d.id] ?? inputFromCents(d.priceCents);
            const changed = value.trim() !== inputFromCents(d.priceCents);
            return (
              <li key={d.id} className="flex items-center gap-2 px-3 py-2">
                <div className="min-w-0 flex-1">
                  <div className="truncate text-[14px] font-semibold">{d.name}</div>
                  <div className="text-[12px] text-text-dimmed">{formatDuration(d.durationMinutes)}</div>
                </div>
                <input
                  aria-label={`Price of ${d.name}`}
                  className={`${inputClass} !h-9 !w-20 shrink-0 text-right`}
                  inputMode="decimal"
                  value={value}
                  onChange={(e) => setPrices({ ...prices, [d.id]: e.target.value })}
                />
                {changed ? (
                  <Button small variant="soft" disabled={busy} onClick={() => run(() => editServicePrice(appointment.id, d.id, centsFromInput(value)))}>
                    Save
                  </Button>
                ) : (
                  <Button small variant="ghost" aria-label={`Remove ${d.name}`} disabled={busy} onClick={() => run(() => removeService(appointment.id, d.id))}>
                    <span className="material-symbols-outlined text-[18px]">close</span>
                  </Button>
                )}
              </li>
            );
          })}
          <li className="flex items-center justify-between px-3 py-2 text-[13px]">
            <span className="text-text-dimmed">Services total</span>
            <span className="font-bold">{formatMoney(total)}</span>
          </li>
        </ul>
      )}

      {bookedMissing && appointment.serviceName && (
        <Button small variant="soft" className="mb-2" disabled={busy} onClick={() => add(appointment.serviceId as string)}>
          <span className="material-symbols-outlined text-[18px]">add</span>
          Booked: {appointment.serviceName}
        </Button>
      )}

      {choices.length > 0 && (
        <div className="flex gap-2">
          <select aria-label="Service to add" className={`${inputClass} min-w-0 flex-1`} value={serviceId} onChange={(e) => choose(e.target.value)}>
            <option value="">Add a service…</option>
            {choices.map((s) => (
              <option key={s.id} value={s.id}>
                {s.name}
              </option>
            ))}
          </select>
          {serviceId && <input aria-label="Price" className={`${inputClass} !w-24 shrink-0 text-right`} inputMode="decimal" value={price} onChange={(e) => setPrice(e.target.value)} />}
          <Button
            variant="soft"
            disabled={busy || !serviceId}
            onClick={async () => {
              await add(serviceId, price.trim() === '' ? undefined : centsFromInput(price));
              setServiceId('');
              setPrice('');
            }}
          >
            Add
          </Button>
        </div>
      )}
      <p className="mt-1.5 text-[12px] text-text-dimmed">
        The total follows these prices, unless you set an agreed price. The calendar only changes for a future appointment, and only after you confirm.
      </p>
      {error && (
        <p role="alert" className="mt-2 rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
    </section>
  );
}
