import { useMemo, useState } from 'react';
import { createSurvey, deleteSurvey, duplicateSurvey, updateSurvey } from '../../api/owner';
import type { DateMode, PublicQuestion, QuestionType, Survey, SurveyAnswers, SurveyPosition, SurveyQuestion } from '../../api/types';
import { errorMessage } from '../../lib/errors';
import { DATE_MODE_LABEL, HAS_OPTIONS, NUMBER_TYPING, QUESTION_TYPE_LABEL, parseNumber } from '../../lib/survey';
import StackSheet from '../Shared/StackSheet';
import { confirmDialog } from '../Shared/confirmDialog';
import SurveyForm from '../public/SurveyForm';
import Button from '../ui/Button';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Segmented from '../ui/Segmented';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';

const POSITION_OPTIONS: { value: SurveyPosition; label: string }[] = [
  { value: 'BEFORE_TIME', label: 'Before the time' },
  { value: 'AFTER_TIME', label: 'After the time' },
];

const DATE_MODE_OPTIONS = (Object.keys(DATE_MODE_LABEL) as DateMode[]).map((value) => ({ value, label: DATE_MODE_LABEL[value] }));

/** An editable question: the options are typed in one box, separated by commas; a Number's range is typed as text. */
interface Draft extends Omit<SurveyQuestion, 'options' | 'numberMin' | 'numberMax'> {
  optionsText: string;
  numberMinText: string;
  numberMaxText: string;
}

function toDraft(q: SurveyQuestion): Draft {
  const { options, numberMin, numberMax, ...rest } = q;
  return {
    ...rest,
    optionsText: options.join(', '),
    numberMinText: numberMin == null ? '' : String(numberMin),
    numberMaxText: numberMax == null ? '' : String(numberMax),
  };
}

function optionsOf(q: Draft): string[] {
  return q.optionsText
    .split(/[,\n]/)
    .map((o) => o.trim())
    .filter((o, i, all) => o !== '' && all.indexOf(o) === i);
}

function newQuestion(): Draft {
  return {
    id: crypto.randomUUID(),
    label: '',
    helpText: null,
    type: 'SHORT_TEXT',
    optionsText: '',
    numberMinText: '',
    numberMaxText: '',
    dateMode: null,
    required: false,
    active: true,
    showIfQuestionId: null,
    showIfAnswer: null,
  };
}

function QuestionCard({
  q,
  index,
  total,
  earlier,
  onChange,
  onMove,
  onRemove,
}: {
  q: Draft;
  index: number;
  total: number;
  /** Earlier questions this one can depend on (those that are not conditional themselves). */
  earlier: Draft[];
  onChange: (next: Draft) => void;
  onMove: (direction: -1 | 1) => void;
  onRemove: () => void;
}) {
  const controlling = earlier.find((e) => e.id === q.showIfQuestionId);
  const answerChoices = !controlling ? [] : controlling.type === 'YES_NO' ? ['Yes', 'No'] : HAS_OPTIONS.has(controlling.type) ? optionsOf(controlling) : null;
  return (
    <li className={`rounded-2xl border border-hud-border bg-card-bg p-3.5 ${q.active ? '' : 'opacity-60'}`}>
      <div className="mb-3 flex items-center justify-between gap-2">
        <span className="text-[12px] font-bold text-text-dimmed">Question {index + 1}</span>
        <div className="flex items-center">
          <button type="button" aria-label={`Move question ${index + 1} up`} disabled={index === 0} onClick={() => onMove(-1)} className="flex h-8 w-8 items-center justify-center rounded-full text-text-dimmed hover:bg-hover disabled:opacity-25">
            <span className="material-symbols-outlined text-[20px]">arrow_upward</span>
          </button>
          <button type="button" aria-label={`Move question ${index + 1} down`} disabled={index === total - 1} onClick={() => onMove(1)} className="flex h-8 w-8 items-center justify-center rounded-full text-text-dimmed hover:bg-hover disabled:opacity-25">
            <span className="material-symbols-outlined text-[20px]">arrow_downward</span>
          </button>
          <button type="button" aria-label={`Remove question ${index + 1}`} onClick={onRemove} className="flex h-8 w-8 items-center justify-center rounded-full text-danger hover:bg-danger/10">
            <span className="material-symbols-outlined text-[20px]">delete</span>
          </button>
        </div>
      </div>
      <div className="space-y-3">
        <Field label="Question">
          <input className={inputClass} value={q.label} maxLength={200} placeholder="What is your hair length?" onChange={(e) => onChange({ ...q, label: e.target.value })} />
        </Field>
        <Field label="Answer type">
          <select className={inputClass} value={q.type} onChange={(e) => onChange({ ...q, type: e.target.value as QuestionType })}>
            {(Object.keys(QUESTION_TYPE_LABEL) as QuestionType[]).map((t) => (
              <option key={t} value={t}>
                {QUESTION_TYPE_LABEL[t]}
              </option>
            ))}
          </select>
        </Field>
        {HAS_OPTIONS.has(q.type) && (
          <Field label="Choices" hint="Separate them with commas, at least two. For example: Short, Medium, Long">
            <input
              className={inputClass}
              placeholder="Short, Medium, Long"
              value={q.optionsText}
              onChange={(e) => onChange({ ...q, optionsText: e.target.value })}
            />
          </Field>
        )}
        {q.type === 'NUMBER' && (
          <div className="grid grid-cols-2 gap-2">
            <Field label="Smallest answer" hint="Optional">
              <input
                className={inputClass}
                inputMode="decimal"
                placeholder="No limit"
                value={q.numberMinText}
                onChange={(e) => NUMBER_TYPING.test(e.target.value) && onChange({ ...q, numberMinText: e.target.value })}
              />
            </Field>
            <Field label="Largest answer" hint="Optional">
              <input
                className={inputClass}
                inputMode="decimal"
                placeholder="No limit"
                value={q.numberMaxText}
                onChange={(e) => NUMBER_TYPING.test(e.target.value) && onChange({ ...q, numberMaxText: e.target.value })}
              />
            </Field>
          </div>
        )}
        {q.type === 'DATE' && (
          <div>
            <SectionLabel className="mb-1.5">The client picks</SectionLabel>
            <Segmented
              label={`Question ${index + 1} asks for`}
              value={q.dateMode ?? 'DATE'}
              options={DATE_MODE_OPTIONS}
              onChange={(mode) => onChange({ ...q, dateMode: mode })}
            />
          </div>
        )}
        <Field label="Help text" hint="Optional, shown under the question.">
          <input className={inputClass} value={q.helpText ?? ''} maxLength={400} onChange={(e) => onChange({ ...q, helpText: e.target.value || null })} />
        </Field>
        <div className="flex items-center justify-between gap-3">
          <span className="text-[14px] font-semibold">Required</span>
          <Toggle checked={q.required} onChange={(v) => onChange({ ...q, required: v })} label={`Question ${index + 1} is required`} />
        </div>
        <div className="flex items-center justify-between gap-3">
          <span>
            <span className="block text-[14px] font-semibold">Asked in new bookings</span>
            <span className="block text-[12px] text-text-dimmed">Off keeps past answers but stops asking.</span>
          </span>
          <Toggle checked={q.active} onChange={(v) => onChange({ ...q, active: v })} label={`Question ${index + 1} is asked`} />
        </div>
        {earlier.length > 0 && (
          <div className="rounded-xl bg-sunken p-3">
            <Field label="Show only if">
              <select
                className={inputClass}
                value={q.showIfQuestionId ?? ''}
                onChange={(e) => onChange({ ...q, showIfQuestionId: e.target.value || null, showIfAnswer: null })}
              >
                <option value="">Always show</option>
                {earlier.map((e) => (
                  <option key={e.id} value={e.id}>
                    {e.label.trim() || 'Untitled question'}
                  </option>
                ))}
              </select>
            </Field>
            {controlling && (
              <div className="mt-3">
                <Field label="Is answered with">
                  {answerChoices ? (
                    <select className={inputClass} value={q.showIfAnswer ?? ''} onChange={(e) => onChange({ ...q, showIfAnswer: e.target.value || null })}>
                      <option value="">Choose an answer</option>
                      {answerChoices.map((c) => (
                        <option key={c} value={c}>
                          {c}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <input className={inputClass} value={q.showIfAnswer ?? ''} onChange={(e) => onChange({ ...q, showIfAnswer: e.target.value || null })} />
                  )}
                </Field>
              </div>
            )}
          </div>
        )}
      </div>
    </li>
  );
}

/** Create or edit a survey. Editing never changes answers already given: they keep the question as it was worded then. */
export default function SurveySheet({ survey, onClose, onSaved }: { survey?: Survey; onClose: () => void; onSaved: () => void }) {
  const [name, setName] = useState(survey?.name ?? '');
  const [intro, setIntro] = useState(survey?.intro ?? '');
  const [position, setPosition] = useState<SurveyPosition>(survey?.position ?? 'AFTER_TIME');
  const [active, setActive] = useState(survey?.active ?? true);
  const [questions, setQuestions] = useState<Draft[]>((survey?.questions ?? []).map(toDraft));
  const [previewAnswers, setPreviewAnswers] = useState<SurveyAnswers>({});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const update = (id: string, next: Draft) => setQuestions((list) => list.map((q) => (q.id === id ? next : q)));
  const move = (index: number, direction: -1 | 1) =>
    setQuestions((list) => {
      const next = [...list];
      const target = index + direction;
      if (target < 0 || target >= next.length) return list;
      [next[index], next[target]] = [next[target], next[index]];
      return next;
    });
  const remove = async (q: Draft) => {
    const saved = survey?.questions.some((s) => s.id === q.id);
    if (saved) {
      const ok = await confirmDialog({
        title: 'Remove this question?',
        message: 'If clients already answered it, it is only switched off: their answers stay on their bookings.',
        confirmLabel: 'Remove question',
        cancelLabel: 'Keep it',
      });
      if (!ok) return;
    }
    setQuestions((list) => list.filter((x) => x.id !== q.id).map((x) => (x.showIfQuestionId === q.id ? { ...x, showIfQuestionId: null, showIfAnswer: null } : x)));
  };

  const preview = useMemo(() => {
    const shown: PublicQuestion[] = questions
      .filter((q) => q.active)
      .map((q) => ({
        id: q.id,
        label: q.label.trim() || 'Untitled question',
        helpText: q.helpText,
        type: q.type,
        options: optionsOf(q),
        required: q.required,
        showIfQuestionId: q.showIfQuestionId,
        showIfAnswer: q.showIfAnswer,
        numberMin: q.type === 'NUMBER' ? parseNumber(q.numberMinText) : null,
        numberMax: q.type === 'NUMBER' ? parseNumber(q.numberMaxText) : null,
        dateMode: q.type === 'DATE' ? (q.dateMode ?? 'DATE') : null,
      }));
    return { intro: intro.trim() || null, questions: shown };
  }, [questions, intro]);

  const save = async () => {
    if (!name.trim()) return setError('Please give the survey a name.');
    for (const [i, q] of questions.entries()) {
      if (!q.label.trim()) return setError(`Question ${i + 1} needs some text.`);
      if (HAS_OPTIONS.has(q.type) && optionsOf(q).length < 2) return setError(`Question ${i + 1} needs at least two different choices.`);
      if (q.showIfQuestionId && !q.showIfAnswer) return setError(`Question ${i + 1}: choose the answer that shows it.`);
      if (q.type === 'NUMBER') {
        const min = parseNumber(q.numberMinText);
        const max = parseNumber(q.numberMaxText);
        if ((q.numberMinText.trim() && min === null) || (q.numberMaxText.trim() && max === null)) {
          return setError(`Question ${i + 1}: the smallest and largest answers must be numbers.`);
        }
        if (min !== null && max !== null && min > max) return setError(`Question ${i + 1}: the smallest answer is bigger than the largest.`);
      }
    }
    setBusy(true);
    setError(null);
    const input = {
      name: name.trim(),
      intro: intro.trim(),
      position,
      active,
      questions: questions.map((d) => ({
        id: d.id,
        label: d.label.trim(),
        helpText: d.helpText,
        type: d.type,
        options: HAS_OPTIONS.has(d.type) ? optionsOf(d) : [],
        required: d.required,
        active: d.active,
        showIfQuestionId: d.showIfQuestionId,
        showIfAnswer: d.showIfAnswer,
        numberMin: d.type === 'NUMBER' ? parseNumber(d.numberMinText) : null,
        numberMax: d.type === 'NUMBER' ? parseNumber(d.numberMaxText) : null,
        dateMode: d.type === 'DATE' ? (d.dateMode ?? 'DATE') : null,
      })),
    };
    try {
      if (survey) await updateSurvey(survey.id, input);
      else await createSurvey(input);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const copy = async () => {
    if (!survey) return;
    setBusy(true);
    try {
      await duplicateSurvey(survey.id);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const remove_ = async () => {
    if (!survey) return;
    const ok = await confirmDialog({
      title: `Delete "${survey.name}"?`,
      message: 'This cannot be undone. A survey that a group, link or client still uses cannot be deleted.',
      confirmLabel: 'Delete survey',
      cancelLabel: 'Keep it',
    });
    if (!ok) return;
    setBusy(true);
    try {
      await deleteSurvey(survey.id);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const usedBy = survey?.usedBy;
  const usedList = usedBy ? [...usedBy.groups.map((g) => `Group ${g}`), ...usedBy.links.map((l) => `Link ${l}`), ...(usedBy.clients > 0 ? [`${usedBy.clients} client${usedBy.clients === 1 ? '' : 's'}`] : []), ...(usedBy.business ? ['Business default'] : [])] : [];

  return (
    <StackSheet title={survey ? 'Edit survey' : 'New survey'} subtitle={survey?.name} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4 pb-6">
        <Field label="Name" hint="Only you see this.">
          <input className={inputClass} value={name} maxLength={120} onChange={(e) => setName(e.target.value)} placeholder="Braids intake" />
        </Field>
        <Field label="Introduction" hint="Optional text above the questions.">
          <textarea className={`${inputClass} min-h-20 resize-y`} value={intro} maxLength={1000} onChange={(e) => setIntro(e.target.value)} />
        </Field>
        <div>
          <SectionLabel className="mb-1.5">Where it appears</SectionLabel>
          <Segmented label="Survey position" value={position} options={POSITION_OPTIONS} onChange={setPosition} />
        </div>
        <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
          <div>
            <div className="text-[14px] font-semibold">Turned on</div>
            <div className="text-[12px] text-text-dimmed">Off hides the whole survey from clients.</div>
          </div>
          <Toggle checked={active} onChange={setActive} label="Survey is turned on" />
        </div>
        {usedList.length > 0 && (
          <div>
            <SectionLabel className="mb-1.5">Used by</SectionLabel>
            <div className="flex flex-wrap gap-1.5">
              {usedList.map((u) => (
                <span key={u} className="rounded-full bg-hover px-2.5 py-1 text-[12px] font-semibold">
                  {u}
                </span>
              ))}
            </div>
          </div>
        )}

        <SectionLabel>Questions ({questions.length})</SectionLabel>
        {questions.length === 0 && <p className="text-[13px] text-text-dimmed">No questions yet.</p>}
        <ul className="space-y-3">
          {questions.map((q, index) => (
            <QuestionCard
              key={q.id}
              q={q}
              index={index}
              total={questions.length}
              earlier={questions.slice(0, index).filter((e) => !e.showIfQuestionId)}
              onChange={(next) => update(q.id, next)}
              onMove={(d) => move(index, d)}
              onRemove={() => remove(q)}
            />
          ))}
        </ul>
        <Button block variant="soft" onClick={() => setQuestions((list) => [...list, newQuestion()])}>
          <span className="material-symbols-outlined text-[18px]">add</span>
          Add a question
        </Button>

        <div>
          <SectionLabel className="mb-2">Preview on a phone</SectionLabel>
          <div className="mx-auto w-full max-w-[320px] rounded-[28px] border-4 border-hud-border bg-card-bg p-4 shadow-sm" aria-label="Phone preview of the survey">
            <div className="mb-3 text-center text-[11px] font-extrabold uppercase tracking-[2px] text-text-dimmed">A few questions</div>
            {preview.questions.length === 0 && !preview.intro ? (
              <p className="py-6 text-center text-[13px] text-text-dimmed">Add a question to see it here.</p>
            ) : (
              <SurveyForm survey={preview} answers={previewAnswers} onChange={setPreviewAnswers} />
            )}
          </div>
        </div>

        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy} onClick={save}>
          {busy ? 'Saving…' : survey ? 'Save survey' : 'Create survey'}
        </Button>
        {survey && (
          <div className="grid grid-cols-2 gap-2">
            <Button variant="soft" disabled={busy} onClick={copy}>
              Duplicate
            </Button>
            <Button variant="danger" disabled={busy} onClick={remove_}>
              Delete
            </Button>
          </div>
        )}
      </div>
    </StackSheet>
  );
}
