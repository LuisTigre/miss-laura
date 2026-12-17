import type { EffectiveRules, OwnerService, RuleSet, ServiceSelection } from '../../api/types';
import { INHERITED_TEXT, SELECTION_LABEL } from '../../lib/rules';
import Field from '../ui/Field';
import { inputClass } from '../ui/classes';

interface RulesEditorProps {
  value: RuleSet;
  /** What each empty field falls back to, shown as "Inherited: ...". */
  inherited: EffectiveRules;
  onChange: (next: RuleSet) => void;
  /** Which fields to show: the booking flow, or the limits (prices, notice, buffer). */
  part: 'flow' | 'limits';
  /** Services a preset can point at (the group's, narrowed by the link's list). */
  services?: OwnerService[];
  /** Fields a level does not have (a client has no buffer or time-only length). */
  hide?: (keyof RuleSet)[];
}

function Inherit({ active, text, onReset }: { active: boolean; text: string; onReset: () => void }) {
  return (
    <span className="mt-1 flex items-center justify-between gap-2 text-[12px] text-text-dimmed">
      {active ? <span>Own value. Inherited: {text}</span> : <span>Inherited: {text}</span>}
      {active && (
        <button type="button" onClick={onReset} className="shrink-0 font-semibold text-brand">
          Reset to inherited
        </button>
      )}
    </span>
  );
}

function NumberRule({
  label,
  suffix,
  value,
  placeholder,
  inheritedText,
  onChange,
}: {
  label: string;
  suffix: string;
  value: number | null;
  placeholder: number;
  inheritedText: string;
  onChange: (n: number | null) => void;
}) {
  return (
    <div>
      <Field label={label}>
        <div className="relative">
          <input
            className={`${inputClass} pr-24`}
            inputMode="numeric"
            value={value === null ? '' : String(value)}
            placeholder={String(placeholder)}
            onChange={(e) => {
              const digits = e.target.value.replace(/\D/g, '');
              onChange(digits === '' ? null : Number(digits));
            }}
          />
          <span className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[13px] text-text-dimmed">{suffix}</span>
        </div>
      </Field>
      <Inherit active={value !== null} text={inheritedText} onReset={() => onChange(null)} />
    </div>
  );
}

/** One level of the rule chain (group, link or client). An empty field inherits; 0 and "hidden" are real values. */
export default function RulesEditor({ value, inherited, onChange, part, services = [], hide = [] }: RulesEditorProps) {
  const set = <K extends keyof RuleSet>(key: K, next: RuleSet[K]) => onChange({ ...value, [key]: next });
  const effectiveSelection = value.serviceSelection ?? inherited.serviceSelection;

  if (part === 'flow') {
    return (
      <div className="space-y-4">
        <div>
          <Field label="What the client does">
            <select
              className={inputClass}
              value={value.serviceSelection ?? ''}
              onChange={(e) => set('serviceSelection', (e.target.value || null) as ServiceSelection | null)}
            >
              <option value="">Inherited: {SELECTION_LABEL[inherited.serviceSelection]}</option>
              {(Object.keys(SELECTION_LABEL) as ServiceSelection[]).map((key) => (
                <option key={key} value={key}>
                  {SELECTION_LABEL[key]}
                </option>
              ))}
            </select>
          </Field>
          <Inherit active={value.serviceSelection !== null} text={INHERITED_TEXT.serviceSelection(inherited)} onReset={() => set('serviceSelection', null)} />
        </div>

        {effectiveSelection === 'PRESET' && (
          <Field label="The service that is booked" hint="Only services this group offers can be chosen.">
            <select className={inputClass} value={value.defaultServiceId ?? inherited.defaultServiceId ?? ''} onChange={(e) => set('defaultServiceId', e.target.value || null)}>
              <option value="">Choose a service</option>
              {services.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
          </Field>
        )}

        {effectiveSelection === 'TIME_ONLY' && !hide.includes('timeOnlyDurationMinutes') && (
          <NumberRule
            label="Length of the appointment"
            suffix="minutes"
            value={value.timeOnlyDurationMinutes}
            placeholder={inherited.timeOnlyDurationMinutes}
            inheritedText={INHERITED_TEXT.timeOnlyDurationMinutes(inherited)}
            onChange={(n) => set('timeOnlyDurationMinutes', n)}
          />
        )}
        <p className="text-[12px] text-text-dimmed">
          {effectiveSelection === 'CLIENT_CHOOSES' && 'Clients see the services on this page and choose one. With a single service the step is skipped.'}
          {effectiveSelection === 'PRESET' && 'Clients go straight to choosing a time for this service.'}
          {effectiveSelection === 'TIME_ONLY' && 'Clients only choose a day and a time. The booking has no service attached.'}
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div>
        <Field label="Prices on the booking page">
          <select
            className={inputClass}
            value={value.showPrices === null ? '' : value.showPrices ? 'show' : 'hide'}
            onChange={(e) => set('showPrices', e.target.value === '' ? null : e.target.value === 'show')}
          >
            <option value="">Inherited: {INHERITED_TEXT.showPrices(inherited)}</option>
            <option value="show">Show prices</option>
            <option value="hide">Hide prices</option>
          </select>
        </Field>
        <Inherit active={value.showPrices !== null} text={INHERITED_TEXT.showPrices(inherited)} onReset={() => set('showPrices', null)} />
      </div>
      <NumberRule
        label="Earliest booking"
        suffix="min ahead"
        value={value.minNoticeMinutes}
        placeholder={inherited.minNoticeMinutes}
        inheritedText={INHERITED_TEXT.minNoticeMinutes(inherited)}
        onChange={(n) => set('minNoticeMinutes', n)}
      />
      <NumberRule
        label="Furthest booking"
        suffix="days ahead"
        value={value.maxAdvanceDays}
        placeholder={inherited.maxAdvanceDays}
        inheritedText={INHERITED_TEXT.maxAdvanceDays(inherited)}
        onChange={(n) => set('maxAdvanceDays', n)}
      />
      <NumberRule
        label="Client can cancel until"
        suffix="h before"
        value={value.cancellationNoticeHours}
        placeholder={inherited.cancellationNoticeHours}
        inheritedText={INHERITED_TEXT.cancellationNoticeHours(inherited)}
        onChange={(n) => set('cancellationNoticeHours', n)}
      />
      {!hide.includes('bufferMinutes') && (
      <NumberRule
        label="Break after each appointment"
        suffix="minutes"
        value={value.bufferMinutes}
        placeholder={inherited.bufferMinutes}
        inheritedText={INHERITED_TEXT.bufferMinutes(inherited)}
        onChange={(n) => set('bufferMinutes', n)}
      />
      )}
    </div>
  );
}
