import { listSurveys } from '../../api/owner';
import type { EffectiveRules, OwnerService, RuleSet, ServiceSelection } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { PLACEHOLDERS, renderTemplate } from '../../lib/messageTemplate';
import { INHERITED_TEXT, MODES_LABEL, SELECTION_LABEL, modesChoice, modesFromChoice, type ModesChoice } from '../../lib/rules';
import Field from '../ui/Field';
import { inputClass } from '../ui/classes';

interface RulesEditorProps {
  value: RuleSet;
  /** What each empty field falls back to, shown as "Inherited: ...". */
  inherited: EffectiveRules;
  onChange: (next: RuleSet) => void;
  /** Which fields to show: the booking flow, or the limits (prices, notice, buffer). */
  part: 'flow' | 'form' | 'payments' | 'messages' | 'limits';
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

const SURVEY_INHERIT = '';
const SURVEY_NONE = '__none';

function SurveyRule({ value, inherited, onChange }: { value: RuleSet; inherited: EffectiveRules; onChange: (next: RuleSet) => void }) {
  const surveys = useAsync(listSurveys, 'owner-surveys');
  const list = surveys.data ?? [];
  const selected = value.noSurvey ? SURVEY_NONE : (value.surveyId ?? SURVEY_INHERIT);
  const inheritedName = inherited.surveyId ? (list.find((s) => s.id === inherited.surveyId)?.name ?? 'a survey') : 'no survey';
  return (
    <div>
      <Field label="Survey" hint="Questions the client answers while booking. Build them under Surveys.">
        <select
          className={inputClass}
          value={selected}
          onChange={(e) => {
            const v = e.target.value;
            onChange({ ...value, surveyId: v === SURVEY_INHERIT || v === SURVEY_NONE ? null : v, noSurvey: v === SURVEY_NONE ? true : null });
          }}
        >
          <option value={SURVEY_INHERIT}>Inherited: {inheritedName}</option>
          <option value={SURVEY_NONE}>No survey</option>
          {list.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name}
              {s.active ? '' : ' (turned off)'}
            </option>
          ))}
        </select>
      </Field>
      <Inherit
        active={selected !== SURVEY_INHERIT}
        text={inheritedName}
        onReset={() => onChange({ ...value, surveyId: null, noSurvey: null })}
      />
    </div>
  );
}

function TextRule({
  label,
  hint,
  value,
  inheritedValue,
  inheritedLabel,
  rows = 4,
  placeholder,
  preview,
  onChange,
}: {
  label: string;
  hint?: string;
  value: string | null;
  inheritedValue: string | null;
  inheritedLabel: string;
  rows?: number;
  placeholder?: string;
  preview?: boolean;
  onChange: (next: string | null) => void;
}) {
  const shown = value ?? inheritedValue ?? '';
  return (
    <div>
      <Field label={label} hint={hint}>
        <textarea
          className={`${inputClass} resize-y`}
          rows={rows}
          value={value ?? ''}
          placeholder={inheritedValue ?? placeholder}
          onChange={(e) => onChange(e.target.value === '' ? null : e.target.value)}
        />
      </Field>
      <Inherit active={value !== null} text={inheritedValue ? 'the text of the level above' : inheritedLabel} onReset={() => onChange(null)} />
      {preview && shown && (
        <div className="mt-2 rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px] text-text-main">
          <span className="mb-1 block text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">Preview</span>
          <span className="whitespace-pre-line">{renderTemplate(shown)}</span>
        </div>
      )}
    </div>
  );
}

/** One level of the rule chain (group, link or client). An empty field inherits; 0 and "hidden" are real values. */
export default function RulesEditor({ value, inherited, onChange, part, services = [], hide = [] }: RulesEditorProps) {
  const set = <K extends keyof RuleSet>(key: K, next: RuleSet[K]) => onChange({ ...value, [key]: next });
  const effectiveSelection = value.serviceSelection ?? inherited.serviceSelection;
  const effectiveModes = value.paymentModes ?? inherited.paymentModes;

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

  if (part === 'form') {
    const asks = value.askAgreedPrice === null ? 'inherit' : value.askAgreedPrice ? 'yes' : 'no';
    return (
      <div className="space-y-4">
        <div>
          <Field label="Agreed price" hint="Adds a required price field to the form. It becomes the total of the booking.">
            <select
              className={inputClass}
              value={asks}
              onChange={(e) => set('askAgreedPrice', e.target.value === 'inherit' ? null : e.target.value === 'yes')}
            >
              <option value="inherit">Inherited: {INHERITED_TEXT.askAgreedPrice(inherited)}</option>
              <option value="yes">Ask for the agreed price</option>
              <option value="no">Do not ask</option>
            </select>
          </Field>
          <Inherit active={value.askAgreedPrice !== null} text={INHERITED_TEXT.askAgreedPrice(inherited)} onReset={() => set('askAgreedPrice', null)} />
        </div>
        <SurveyRule value={value} inherited={inherited} onChange={onChange} />
      </div>
    );
  }

  if (part === 'payments') {
    const choice = modesChoice(value.paymentModes);
    return (
      <div className="space-y-4">
        <div>
          <Field label="How clients pay" hint="Online uses the card payment for the deposit. Cash or transfer shows your instructions on the confirmation.">
            <select className={inputClass} value={choice} onChange={(e) => set('paymentModes', modesFromChoice(e.target.value as ModesChoice | ''))}>
              <option value="">Inherited: {INHERITED_TEXT.paymentModes(inherited)}</option>
              {(Object.keys(MODES_LABEL) as ModesChoice[]).map((key) => (
                <option key={key} value={key}>
                  {MODES_LABEL[key]}
                </option>
              ))}
            </select>
          </Field>
          <Inherit active={choice !== ''} text={INHERITED_TEXT.paymentModes(inherited)} onReset={() => set('paymentModes', null)} />
        </div>
        {effectiveModes.includes('MANUAL') && !hide.includes('manualPaymentInstructions') && (
          <TextRule
            label="Payment instructions"
            hint="Shown on the confirmation page and in the email, for example your bank account number."
            value={value.manualPaymentInstructions}
            inheritedValue={inherited.manualPaymentInstructions}
            inheritedLabel="none"
            placeholder="Transfer to PL00 0000 0000 0000, title: your name"
            onChange={(next) => set('manualPaymentInstructions', next)}
          />
        )}
      </div>
    );
  }

  if (part === 'messages') {
    return (
      <div className="space-y-4">
        <p className="text-[12px] text-text-dimmed">
          Placeholders you can use: {PLACEHOLDERS.join(' ')}. Leave a text empty to use the one from the level above, or the standard wording.
        </p>
        <TextRule
          label="Confirmation message"
          hint="Replaces the opening sentence of the confirmation email."
          value={value.confirmationMessage}
          inheritedValue={inherited.confirmationMessage}
          inheritedLabel="the standard wording"
          rows={3}
          placeholder="Hi {firstName}, your appointment is confirmed."
          preview
          onChange={(next) => set('confirmationMessage', next)}
        />
        <TextRule
          label="Welcome message"
          hint="An extra paragraph, only in the confirmation of a client's first booking."
          value={value.welcomeMessage}
          inheritedValue={inherited.welcomeMessage}
          inheritedLabel="the standard welcome"
          rows={3}
          placeholder="Welcome, {firstName}! We are looking forward to meeting you."
          preview
          onChange={(next) => set('welcomeMessage', next)}
        />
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
