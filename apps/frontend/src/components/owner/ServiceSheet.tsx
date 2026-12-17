import { useState } from 'react';
import { createService, updateService } from '../../api/owner';
import type { OwnerService, SchedulingMode } from '../../api/types';
import { centsFromInput, formatMoney, inputFromCents } from '../../lib/money';
import { errorMessage } from '../../lib/errors';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import SectionLabel from '../ui/SectionLabel';
import Segmented from '../ui/Segmented';
import Field from '../ui/Field';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';

const COLORS = ['#a8578f', '#d8a0c8', '#e11d48', '#c2410c', '#d97706', '#16a34a', '#0891b2', '#2563eb', '#7c3aed'];
const DURATIONS = [30, 60, 90, 120, 180, 240];

export default function ServiceSheet({
  service,
  onClose,
  onSaved,
}: {
  service?: OwnerService;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [name, setName] = useState(service?.name ?? '');
  const [description, setDescription] = useState(service?.description ?? '');
  const [duration, setDuration] = useState(String(service?.durationMinutes ?? 120));
  const [price, setPrice] = useState(service ? inputFromCents(service.priceCents) : '');
  const [deposit, setDeposit] = useState(service && service.depositCents > 0 ? inputFromCents(service.depositCents) : '');
  const [color, setColor] = useState(service?.color ?? COLORS[0]);
  const [active, setActive] = useState(service?.active ?? true);
  const [mode, setMode] = useState<SchedulingMode>(service?.schedulingMode ?? 'FLEXIBLE');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    const minutes = Number(duration);
    if (!name.trim()) return setError('Please give the service a name.');
    if (!Number.isInteger(minutes) || minutes < 5) return setError('Duration must be at least 5 minutes.');
    if (centsFromInput(deposit || '0') > centsFromInput(price || '0')) return setError('The deposit cannot be higher than the price.');
    setBusy(true);
    setError(null);
    try {
      const input = {
        name: name.trim(),
        slug: service?.slug ?? '',
        description: description.trim(),
        durationMinutes: minutes,
        priceCents: centsFromInput(price || '0'),
        depositCents: centsFromInput(deposit || '0'),
        currency: service?.currency ?? 'PLN',
        color,
        active,
        schedulingMode: mode,
      };
      if (service) await updateService(service.id, input);
      else await createService(input);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet title={service ? 'Edit service' : 'New service'} subtitle={service?.name} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <Field label="Name">
          <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} maxLength={120} autoFocus={!service} />
        </Field>
        <Field label="Description (shown to clients)">
          <textarea className={`${inputClass} min-h-20 resize-none`} value={description} onChange={(e) => setDescription(e.target.value)} />
        </Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Duration (minutes)">
            <input className={inputClass} inputMode="numeric" value={duration} onChange={(e) => setDuration(e.target.value.replace(/\D/g, ''))} />
          </Field>
          <Field label="Price (PLN)">
            <input className={inputClass} inputMode="decimal" value={price} onChange={(e) => setPrice(e.target.value)} placeholder="0" />
          </Field>
        </div>
        <div className="-mt-2 flex flex-wrap gap-1.5">
          {DURATIONS.map((d) => (
            <button
              key={d}
              type="button"
              onClick={() => setDuration(String(d))}
              className={`rounded-full border px-2.5 py-1 text-[12px] font-semibold ${
                Number(duration) === d ? 'border-brand bg-brand/10 text-brand' : 'border-hud-border text-text-dimmed hover:text-text-main'
              }`}
            >
              {d >= 60 && d % 60 === 0 ? `${d / 60} h` : `${d} min`}
            </button>
          ))}
        </div>

        <Field label="Deposit (PLN)" hint="Clients pay this when they book, to hold their time. Leave empty for no deposit.">
          <input className={inputClass} inputMode="decimal" value={deposit} onChange={(e) => setDeposit(e.target.value)} placeholder="0" />
        </Field>

        <div>
          <span className="mb-1.5 block text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">Color on the calendar</span>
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
            <div className="text-[14px] font-semibold">Bookable online</div>
            <div className="text-[12px] text-text-dimmed">Turn off to hide it from clients</div>
          </div>
          <Toggle checked={active} onChange={setActive} label="Bookable online" />
        </div>

        <div>
          <SectionLabel className="mb-2">How it is scheduled</SectionLabel>
          <Segmented
            label="Scheduling mode"
            value={mode}
            onChange={setMode}
            options={[
              { value: 'FLEXIBLE', label: 'Open windows' },
              { value: 'FIXED_SLOTS', label: 'Fixed start times' },
            ]}
          />
          <p className="mt-1.5 text-[12px] text-text-dimmed">
            {mode === 'FIXED_SLOTS'
              ? 'Clients can only start at the times you list for each group, for example 09:00 and 14:00.'
              : 'Clients can start at any time inside the open windows of the group, as long as the service fits.'}
          </p>
        </div>

        {service && (
          <div>
            <SectionLabel className="mb-2">Offered in groups</SectionLabel>
            {service.usedBy.length === 0 ? (
              <p className="text-[13px] text-text-dimmed">No group offers this service yet. Add it to a group on the Groups screen.</p>
            ) : (
              <ul className="space-y-1.5">
                {service.usedBy.map((g) => (
                  <li key={g.groupId} className="flex items-center justify-between gap-2 text-[14px]">
                    <span className="font-semibold">{g.groupName}</span>
                    <span className="text-text-dimmed">
                      {formatMoney(g.priceCents, service.currency)}
                      {g.priceOverridden && ' (group price)'}
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}

        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy} onClick={save}>
          {busy ? 'Saving…' : 'Save service'}
        </Button>
      </div>
    </StackSheet>
  );
}
