import type { PublicQuestion, PublicSurvey, SurveyAnswers } from '../../api/types';
import { NUMBER_TYPING, isShown, parseNumber, rangeText } from '../../lib/survey';
import { inputClass, labelClass } from '../ui/classes';
import { t } from '../../i18n';

interface SurveyFormProps {
  survey: Pick<PublicSurvey, 'intro' | 'questions'>;
  answers: SurveyAnswers;
  onChange: (next: SurveyAnswers) => void;
}

function Choice({ checked, label, type, name, onChange }: { checked: boolean; label: string; type: 'radio' | 'checkbox'; name: string; onChange: () => void }) {
  return (
    <label
      className={`flex cursor-pointer items-center gap-2.5 rounded-xl border px-3.5 py-2.5 text-[15px] transition-colors ${
        checked ? 'border-brand bg-brand/10 font-semibold' : 'border-hud-border bg-sunken hover:border-brand/60'
      }`}
    >
      <input type={type} name={name} checked={checked} onChange={onChange} className="h-4 w-4 accent-brand" />
      {label}
    </label>
  );
}

function Question({ question, value, onChange }: { question: PublicQuestion; value: string | boolean | string[] | undefined; onChange: (v: string | boolean | string[]) => void }) {
  const id = `q-${question.id}`;
  const text = typeof value === 'string' ? value : '';
  switch (question.type) {
    case 'LONG_TEXT':
      return <textarea id={id} className={`${inputClass} min-h-24 resize-y`} value={text} maxLength={2000} onChange={(e) => onChange(e.target.value)} />;
    case 'SHORT_TEXT':
      return <input id={id} className={inputClass} value={text} maxLength={300} onChange={(e) => onChange(e.target.value)} />;
    case 'NUMBER': {
      // A text box that only takes a number: other characters are ignored as they are typed.
      const typed = parseNumber(text);
      const range = rangeText(question.numberMin, question.numberMax);
      const outside =
        typed !== null &&
        ((question.numberMin != null && typed < question.numberMin) || (question.numberMax != null && typed > question.numberMax));
      return (
        <>
          <input
            id={id}
            className={inputClass}
            inputMode="decimal"
            autoComplete="off"
            value={text}
            aria-invalid={outside || undefined}
            onChange={(e) => {
              if (NUMBER_TYPING.test(e.target.value)) onChange(e.target.value);
            }}
          />
          {range && (
            <span className={`mt-1 block text-[12px] ${outside ? 'font-semibold text-danger' : 'text-text-dimmed'}`}>{range}</span>
          )}
        </>
      );
    }
    case 'DATE': {
      const mode = question.dateMode ?? 'DATE';
      const type = mode === 'TIME' ? 'time' : mode === 'DATE_TIME' ? 'datetime-local' : 'date';
      return <input id={id} className={inputClass} type={type} value={text} onChange={(e) => onChange(e.target.value)} />;
    }
    case 'YES_NO':
      return (
        <div className="grid grid-cols-2 gap-2" role="radiogroup" aria-label={question.label}>
          {[true, false].map((option) => (
            <Choice key={String(option)} type="radio" name={id} label={option ? t('common.yes') : t('common.no')} checked={value === option} onChange={() => onChange(option)} />
          ))}
        </div>
      );
    case 'SINGLE_CHOICE':
      return (
        <div className="space-y-2" role="radiogroup" aria-label={question.label}>
          {question.options.map((option) => (
            <Choice key={option} type="radio" name={id} label={option} checked={value === option} onChange={() => onChange(option)} />
          ))}
        </div>
      );
    case 'MULTIPLE_CHOICE': {
      const picked = Array.isArray(value) ? value : [];
      return (
        <div className="space-y-2" role="group" aria-label={question.label}>
          {question.options.map((option) => (
            <Choice
              key={option}
              type="checkbox"
              name={id}
              label={option}
              checked={picked.includes(option)}
              onChange={() => onChange(picked.includes(option) ? picked.filter((p) => p !== option) : [...picked, option])}
            />
          ))}
        </div>
      );
    }
  }
}

/** The questions of a survey, with conditional ones appearing as earlier answers come in. Shared by the booking page and the owner's preview. */
export default function SurveyForm({ survey, answers, onChange }: SurveyFormProps) {
  return (
    <div className="space-y-4">
      {survey.intro && <p className="whitespace-pre-line text-[14px] text-text-dimmed">{survey.intro}</p>}
      {survey.questions
        .filter((q) => isShown(q, survey.questions, answers))
        .map((q) => (
          <div key={q.id}>
            <label htmlFor={`q-${q.id}`} className={labelClass}>
              {q.label}
              {q.required && <span aria-hidden> *</span>}
            </label>
            <Question question={q} value={answers[q.id]} onChange={(v) => onChange({ ...answers, [q.id]: v })} />
            {q.helpText && <span className="mt-1 block text-[12px] text-text-dimmed">{q.helpText}</span>}
          </div>
        ))}
    </div>
  );
}
