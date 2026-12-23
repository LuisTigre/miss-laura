import { useState } from 'react';
import { setClientConsent } from '../../api/owner';
import type { Client, OwnerAppointment } from '../../api/types';
import { errorMessage } from '../../lib/errors';
import { formatMoney } from '../../lib/money';
import { formatDateShort } from '../../lib/time';
import SectionLabel from '../ui/SectionLabel';
import Toggle from '../ui/Toggle';
import { t, lazy } from '../../i18n';

const SOURCE_LABEL = lazy({ BOOKING_FORM: 'o.onTheBookingForm', IN_PERSON: 'o.inPerson' } as const);

/** Whether she agreed to hear about offers and news. The owner can record a yes given in person, or withdraw it. */
export function MarketingConsent({ client, onChanged }: { client: Client; onChanged: () => void }) {
  const [on, setOn] = useState(client.marketingConsent);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const change = async (next: boolean) => {
    setBusy(true);
    setError(null);
    try {
      const updated = await setClientConsent(client.id, next);
      setOn(updated.marketingConsent);
      onChanged();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <section aria-label={t('o.marketingConsent')} className="rounded-2xl border border-hud-border bg-card-bg p-4">
      <div className="flex items-center gap-3">
        <div className="min-w-0 flex-1">
          <div className="text-[15px] font-semibold">{t('o.agreesToOffersAndNews')}</div>
          <div className="text-[12px] text-text-dimmed">
            {on && client.marketingConsentAt
              ? t('o.agreedValueOnValue2', { value: SOURCE_LABEL[client.marketingConsentSource ?? 'IN_PERSON'], value2: formatDateShort(client.marketingConsentAt) })
              : t('o.notAgreedSheIsLeft')}
          </div>
        </div>
        <div className={busy ? 'pointer-events-none opacity-50' : ''}>
          <Toggle checked={on} onChange={change} label={t('o.agreesToOffersAndNews')} />
        </div>
      </div>
      {error && <p role="alert" className="mt-2 text-[13px] font-semibold text-danger">{error}</p>}
    </section>
  );
}

/** What was done for her, newest first, with the price of each. */
export function ServicesDoneSummary({ appointments }: { appointments: OwnerAppointment[] }) {
  const rows = appointments
    .filter((a) => a.status !== 'CANCELLED')
    .flatMap((a) => a.servicesDone.map((d) => ({ ...d, at: a.startAt, key: `${a.id}:${d.id}` })))
    .sort((x, y) => y.at.localeCompare(x.at));
  const names = new Map<string, number>();
  rows.forEach((r) => names.set(r.name, (names.get(r.name) ?? 0) + 1));

  return (
    <div>
      <SectionLabel className="mb-1">{t('o.servicesDone2')}{rows.length})</SectionLabel>
      {rows.length === 0 ? (
        <p className="py-3 text-[13px] text-text-dimmed">{t('o.nothingRecordedYetOpenAn')}</p>
      ) : (
        <>
          <div className="mb-2 mt-1 flex flex-wrap gap-1.5">
            {[...names].map(([name, times]) => (
              <span key={name} className="rounded-full border border-hud-border px-2.5 py-0.5 text-[12px] font-semibold">
                {name}
                {times > 1 ? ` ×${times}` : ''}
              </span>
            ))}
          </div>
          <ul className="divide-y divide-hud-border text-[13px]">
            {rows.map((r) => (
              <li key={r.key} className="flex items-center gap-2 py-1.5">
                <span className="min-w-0 flex-1 truncate">{r.name}</span>
                <span className="text-text-dimmed">{formatDateShort(r.at)}</span>
                <span className="w-16 text-right font-semibold">{formatMoney(r.priceCents)}</span>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}

/** Her survey answers, one block per booking that had a survey. */
export function SurveyAnswersSummary({ appointments }: { appointments: OwnerAppointment[] }) {
  const withAnswers = appointments.filter((a) => a.answers.length > 0);
  if (withAnswers.length === 0) return null;
  return (
    <div>
      <SectionLabel className="mb-1">{t('o.surveyAnswers')}</SectionLabel>
      <ul className="space-y-3 pt-1">
        {withAnswers.map((a) => (
          <li key={a.id} className="rounded-xl border border-hud-border bg-card-bg p-3">
            <div className="mb-1.5 text-[12px] font-semibold text-text-dimmed">
              {formatDateShort(a.startAt)} · {a.serviceName ?? t('o.timeOnly')}
            </div>
            <dl className="space-y-1.5">
              {a.answers.map((answer) => (
                <div key={answer.questionId}>
                  <dt className="text-[12px] text-text-dimmed">{answer.label}</dt>
                  <dd className="whitespace-pre-wrap text-[14px] font-semibold">
                    {Array.isArray(answer.answer) ? answer.answer.join(', ') : typeof answer.answer === 'boolean' ? (answer.answer ? t('o.yes') : t('o.no')) : String(answer.answer)}
                  </dd>
                </div>
              ))}
            </dl>
          </li>
        ))}
      </ul>
    </div>
  );
}
