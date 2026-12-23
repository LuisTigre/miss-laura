import { useState } from 'react';
import { adjustClientPoints, getClientLoyalty, saveClientBirthday } from '../../api/owner';
import type { Client, OwnerAppointment } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { birthdayText, daysInMonth, entryTitle, MONTHS, pointsText, signed } from '../../lib/loyalty';
import { formatDateShort } from '../../lib/time';
import Button from '../ui/Button';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import { inputClass } from '../ui/classes';
import { t } from '../../i18n';

const SHOWN = 8;

/** Her points on the client page: balance, next reward, history, manual adjustment and birthday. Hidden while the program is off. */
export default function ClientLoyalty({ client, appointments, onChanged }: { client: Client; appointments: OwnerAppointment[]; onChanged: () => void }) {
  const stamp = appointments.map((a) => `${a.status}${a.loyalty?.pointsSpent ?? ''}`).join();
  const loyalty = useAsync(() => getClientLoyalty(client.id), `client-loyalty:${client.id}:${stamp}`);
  const [adjusting, setAdjusting] = useState(false);
  const [all, setAll] = useState(false);

  if (!loyalty.data || !loyalty.data.enabled) return null;
  const data = loyalty.data;
  const history = all ? data.history : data.history.slice(0, SHOWN);

  return (
    <section aria-label={t('o.loyalty')} className="space-y-3 rounded-2xl border border-hud-border bg-card-bg p-4">
      <div className="flex items-start gap-3">
        <div className="min-w-0 flex-1">
          <SectionLabel>{t('o.loyaltyPoints')}</SectionLabel>
          <div className="mt-1 font-display text-[28px] font-bold leading-none" data-testid="client-balance">
            {data.balance}
          </div>
          <div className="mt-1 text-[12px] text-text-dimmed">
            {data.nextReward ? t('o.valueToGoForName', { value: pointsText(data.nextReward.pointsToGo), name: data.nextReward.name }) : data.affordable.length > 0 ? t('o.enoughForAReward') : t('o.noRewardSetUpYet')}
          </div>
        </div>
        <Button small variant="soft" onClick={() => setAdjusting((v) => !v)}>
          {t('o.adjustPoints')}
        </Button>
      </div>

      {adjusting && (
        <AdjustForm
          clientId={client.id}
          balance={data.balance}
          onDone={() => {
            setAdjusting(false);
            loyalty.reload();
            onChanged();
          }}
        />
      )}

      <Birthday client={client} onSaved={onChanged} />

      <div>
        <SectionLabel className="mb-1">{t('o.history')}</SectionLabel>
        {data.history.length === 0 ? (
          <p className="py-2 text-[13px] text-text-dimmed">{t('o.noPointsYetTheyAre')}</p>
        ) : (
          <ul className="divide-y divide-hud-border text-[13px]">
            {history.map((entry) => (
              <li key={entry.id} className="flex items-center gap-2 py-1.5">
                <span className="min-w-0 flex-1">
                  <span className="block truncate font-semibold">{entryTitle(entry)}</span>
                  <span className="block text-[12px] text-text-dimmed">
                    {formatDateShort(entry.createdAt)}
                    {entry.createdBy !== 'system' ? ` · ${entry.createdBy}` : ''}
                  </span>
                </span>
                <span className={`shrink-0 font-bold ${entry.points < 0 ? 'text-danger' : 'text-success'}`}>{signed(entry.points)}</span>
              </li>
            ))}
          </ul>
        )}
        {data.history.length > SHOWN && (
          <Button small variant="ghost" className="mt-1" onClick={() => setAll((v) => !v)}>
            {all ? t('o.showFewer') : t('o.showAllHistory', { history: data.history.length })}
          </Button>
        )}
      </div>
    </section>
  );
}

function AdjustForm({ clientId, balance, onDone }: { clientId: string; balance: number; onDone: () => void }) {
  const [points, setPoints] = useState('');
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async () => {
    const n = Number(points.trim());
    if (!Number.isInteger(n) || n === 0) return setError(t('o.enterAWholeNumberOf'));
    if (balance + n < 0) return setError(t('o.sheOnlyHasValue', { value: pointsText(balance) }));
    if (!note.trim()) return setError(t('o.addAShortReasonIt'));
    setBusy(true);
    setError(null);
    try {
      await adjustClientPoints(clientId, n, note.trim());
      onDone();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-3 rounded-xl border border-hud-border bg-sunken p-3">
      <div className="grid grid-cols-[7rem_1fr] gap-3">
        <Field label={t('o.points')} hint={t('o.minusTakesAway')}>
          <input className={inputClass} inputMode="numeric" value={points} placeholder="20" onChange={(e) => setPoints(e.target.value.replace(/[^\d-]/g, ''))} />
        </Field>
        <Field label={t('o.reason')}>
          <input className={inputClass} value={note} maxLength={300} placeholder={t('o.referredAFriend')} onChange={(e) => setNote(e.target.value)} />
        </Field>
      </div>
      {error && <p role="alert" className="text-[13px] font-semibold text-danger">{error}</p>}
      <Button block disabled={busy} onClick={submit}>
        {busy ? t('o.saving') : t('o.saveAdjustment')}
      </Button>
    </div>
  );
}

/** Day and month only, optional. Used for birthday points and nothing else. */
function Birthday({ client, onSaved }: { client: Client; onSaved: () => void }) {
  const [month, setMonth] = useState(client.birthdayMonth ? String(client.birthdayMonth) : '');
  const [day, setDay] = useState(client.birthdayDay ? String(client.birthdayDay) : '');
  const [stored, setStored] = useState({ month: client.birthdayMonth, day: client.birthdayDay });
  const [editing, setEditing] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async (nextMonth: number | null, nextDay: number | null) => {
    setBusy(true);
    setError(null);
    try {
      const updated = await saveClientBirthday(client.id, nextMonth, nextDay);
      const savedMonth = updated?.birthdayMonth ?? nextMonth;
      const savedDay = updated?.birthdayDay ?? nextDay;
      setStored({ month: savedMonth, day: savedDay });
      setMonth(savedMonth ? String(savedMonth) : '');
      setDay(savedDay ? String(savedDay) : '');
      setEditing(false);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const submit = () => {
    if (!month || !day) return setError(t('o.chooseBothADayAnd'));
    const m = Number(month);
    const d = Number(day);
    if (d < 1 || d > daysInMonth(m)) return setError(t('o.valueHasNoDayD', { value: MONTHS[m - 1], d }));
    void save(m, d);
  };

  const text = birthdayText(stored.month, stored.day);

  return (
    <div className="rounded-xl border border-hud-border bg-sunken p-3">
      <div className="flex items-center gap-3">
        <div className="min-w-0 flex-1">
          <div className="text-[12px] font-semibold text-text-dimmed">{t('o.birthdayDayAndMonth')}</div>
          <div className="text-[14px] font-semibold">{text ?? t('o.notSet')}</div>
        </div>
        <Button small variant="soft" onClick={() => setEditing((v) => !v)}>
          {editing ? t('o.cancel') : text ? t('o.change') : t('o.add')}
        </Button>
      </div>
      {editing && (
        <div className="mt-3 space-y-3">
          <div className="grid grid-cols-[5rem_1fr] gap-3">
            <Field label={t('o.day')}>
              <input className={inputClass} inputMode="numeric" value={day} maxLength={2} onChange={(e) => setDay(e.target.value.replace(/\D/g, ''))} />
            </Field>
            <Field label={t('o.month')}>
              <select className={inputClass} value={month} onChange={(e) => setMonth(e.target.value)}>
                <option value="">{t('o.choose')}</option>
                {MONTHS.map((name, i) => (
                  <option key={name} value={i + 1}>
                    {name}
                  </option>
                ))}
              </select>
            </Field>
          </div>
          <p className="text-[12px] text-text-dimmed">{t('o.onlyUsedToGiveBirthday')}</p>
          {error && <p role="alert" className="text-[13px] font-semibold text-danger">{error}</p>}
          <div className="flex gap-2">
            <Button className="flex-1" disabled={busy} onClick={submit}>
              {t('o.saveBirthday')}
            </Button>
            {text && (
              <Button variant="danger" disabled={busy} onClick={() => save(null, null)}>
                {t('o.clear')}
              </Button>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
