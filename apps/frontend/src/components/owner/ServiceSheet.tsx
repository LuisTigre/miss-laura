import { useState } from 'react';
import { createService, getProfile, updateService } from '../../api/owner';
import { useAsync } from '../../hooks/useAsync';
import ServicePhotosField from './ServicePhotosField';
import type { OwnerService, SchedulingMode } from '../../api/types';
import { centsFromInput, formatMoney, inputFromCents } from '../../lib/money';
import { errorMessage } from '../../lib/errors';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import SectionLabel from '../ui/SectionLabel';
import Field from '../ui/Field';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';
import { t } from '../../i18n';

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
  const profile = useAsync(getProfile, 'owner-profile');
  const [name, setName] = useState(service?.name ?? '');
  const [description, setDescription] = useState(service?.description ?? '');
  const [photos, setPhotos] = useState<string[]>(service?.photoUrls ?? []);
  const [duration, setDuration] = useState(String(service?.durationMinutes ?? 120));
  const [price, setPrice] = useState(service ? inputFromCents(service.priceCents) : '');
  const [deposit, setDeposit] = useState(service && service.depositCents > 0 ? inputFromCents(service.depositCents) : '');
  const [color, setColor] = useState(service?.color ?? COLORS[0]);
  const [active, setActive] = useState(service?.active ?? true);
  const [mode, setMode] = useState<SchedulingMode>(service?.schedulingMode ?? 'FIXED_SLOTS');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // A new service takes the business's default currency; an existing one keeps its own.
  const currency = service?.currency ?? profile.data?.defaultCurrency ?? 'PLN';

  const save = async () => {
    const minutes = Number(duration);
    if (!name.trim()) return setError(t('o.pleaseGiveTheServiceA'));
    if (!Number.isInteger(minutes) || minutes < 5) return setError(t('o.durationMustBeAtLeast'));
    if (centsFromInput(deposit || '0') > centsFromInput(price || '0')) return setError(t('o.theDepositCannotBeHigher'));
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
        currency,
        color,
        active,
        schedulingMode: mode,
        photoUrls: photos,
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
    <StackSheet title={service ? t('o.editService') : t('o.newService')} subtitle={service?.name} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <Field label={t('o.name')}>
          <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} maxLength={120} autoFocus={!service} />
        </Field>
        <Field label={t('o.descriptionShownToClients')}>
          <textarea className={`${inputClass} min-h-20 resize-none`} value={description} onChange={(e) => setDescription(e.target.value)} />
        </Field>
        <ServicePhotosField photos={photos} onChange={setPhotos} />
        <div className="grid grid-cols-2 gap-3">
          <Field label={t('o.durationMinutes')}>
            <input className={inputClass} inputMode="numeric" value={duration} onChange={(e) => setDuration(e.target.value.replace(/\D/g, ''))} />
          </Field>
          <Field label={t('o.priceCurrency', { currency })}>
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

        <fieldset>
          <legend className="mb-1.5 block text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('o.howTimesAreOffered')}</legend>
          <div className="grid gap-2 sm:grid-cols-2">
            {(['FIXED_SLOTS', 'FLEXIBLE'] as SchedulingMode[]).map((m) => (
              <button
                key={m}
                type="button"
                aria-pressed={mode === m}
                onClick={() => setMode(m)}
                className={`rounded-xl border p-3 text-left transition-colors ${mode === m ? 'border-brand bg-brand/10' : 'border-hud-border hover:bg-hover'}`}
              >
                <span className={`flex items-center gap-1.5 text-[14px] font-bold ${mode === m ? 'text-brand' : ''}`}>
                  <span className="material-symbols-outlined text-[18px]">{m === 'FIXED_SLOTS' ? 'crop_square' : 'view_week'}</span>
                  {t(m === 'FIXED_SLOTS' ? 'o.modeWhole' : 'o.modeDivided')}
                </span>
                <span className="mt-1 block text-[12px] leading-snug text-text-dimmed">{t(m === 'FIXED_SLOTS' ? 'o.modeWholeHint' : 'o.modeDividedHint')}</span>
              </button>
            ))}
          </div>
        </fieldset>

        <Field label={t('o.depositCurrency', { currency })} hint={t('o.clientsPayThisWhenThey')}>
          <input className={inputClass} inputMode="decimal" value={deposit} onChange={(e) => setDeposit(e.target.value)} placeholder="0" />
        </Field>

        <div>
          <span className="mb-1.5 block text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('o.colorOnTheCalendar')}</span>
          <div className="flex flex-wrap gap-2.5">
            {COLORS.map((c) => (
              <button
                key={c}
                type="button"
                aria-label={t('o.colorC', { c })}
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
            <div className="text-[14px] font-semibold">{t('o.bookableOnline')}</div>
            <div className="text-[12px] text-text-dimmed">{t('o.turnOffToHideIt')}</div>
          </div>
          <Toggle checked={active} onChange={setActive} label={t('o.bookableOnline')} />
        </div>

        {service && (
          <div>
            <SectionLabel className="mb-2">{t('o.offeredInGroups')}</SectionLabel>
            {service.usedBy.length === 0 ? (
              <p className="text-[13px] text-text-dimmed">{t('o.noGroupOffersThisService')}</p>
            ) : (
              <ul className="space-y-1.5">
                {service.usedBy.map((g) => (
                  <li key={g.groupId} className="flex items-center justify-between gap-2 text-[14px]">
                    <span className="font-semibold">{g.groupName}</span>
                    <span className="text-text-dimmed">
                      {formatMoney(g.priceCents, service.currency)}
                      {g.priceOverridden && t('o.groupPrice')}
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
          {busy ? t('o.saving') : t('o.saveService')}
        </Button>
      </div>
    </StackSheet>
  );
}
