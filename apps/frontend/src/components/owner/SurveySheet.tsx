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
import { t as tr, lazy } from '../../i18n';

const POSITION_OPTIONS: { value: SurveyPosition; label: string }[] = lazy([
  { value: 'BEFORE_TIME', label: 'o.beforeTheTime' },
  { value: 'AFTER_TIME', label: 'o.afterTheTime' },
]);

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
  const answerChoices = !controlling ? [] : controlling.type === 'YES_NO' ? [tr('o.yes'), tr('o.no')] : HAS_OPTIONS.has(controlling.type) ? optionsOf(controlling) : null;
  return (
    <li className={`rounded-2xl border border-hud-border bg-card-bg p-3.5 ${q.active ? '' : 'opacity-60'}`}>
      <div className="mb-3 flex items-center justify-between gap-2">
        <span className="text-[12px] font-bold text-text-dimmed">{tr('o.question')}{' '}{index + 1}</span>
        <div className="flex items-center">
          <button type="button" aria-label={tr('o.moveQuestionValueUp', { value: index + 1 })} disabled={index === 0} onClick={() => onMove(-1)} className="flex h-8 w-8 items-center justify-center rounded-full text-text-dimmed hover:bg-hover disabled:opacity-25">
            <span className="material-symbols-outlined text-[20px]">arrow_upward</span>
          </button>
          <button type="button" aria-label={tr('o.moveQuestionValueDown', { value: index + 1 })} disabled={index === total - 1} onClick={() => onMove(1)} className="flex h-8 w-8 items-center justify-center rounded-full text-text-dimmed hover:bg-hover disabled:opacity-25">
            <span className="material-symbols-outlined text-[20px]">arrow_downward</span>
          </button>
          <button type="button" aria-label={tr('o.removeQuestionValue', { value: index + 1 })} onClick={onRemove} className="flex h-8 w-8 items-center justify-center rounded-full text-danger hover:bg-danger/10">
            <span className="material-symbols-outlined text-[20px]">delete</span>
          </button>
        </div>
      </div>
      <div className="space-y-3">
        <Field label={tr('o.question')}>
          <input className={inputClass} value={q.label} maxLength={200} placeholder={tr('o.whatIsYourHairLength')} onChange={(e) => onChange({ ...q, label: e.target.value })} />
        </Field>
        <Field label={tr('o.answerType')}>
          <select className={inputClass} value={q.type} onChange={(e) => onChange({ ...q, type: e.target.value as QuestionType })}>
            {(Object.keys(QUESTION_TYPE_LABEL) as QuestionType[]).map((t) => (
              <option key={t} value={t}>
                {QUESTION_TYPE_LABEL[t]}
              </option>
            ))}
          </select>
        </Field>
        {HAS_OPTIONS.has(q.type) && (
          <Field label={tr('o.choices')} hint={tr('o.separateThemWithCommasAt')}>
            <input
              className={inputClass}
              placeholder={tr('o.shortMediumLong')}
              value={q.optionsText}
              onChange={(e) => onChange({ ...q, optionsText: e.target.value })}
            />
          </Field>
        )}
        {q.type === 'NUMBER' && (
          <div className="grid grid-cols-2 gap-2">
            <Field label={tr('o.smallestAnswer')} hint={tr('o.optional')}>
              <input
                className={inputClass}
                inputMode="decimal"
                placeholder={tr('o.noLimit2')}
                value={q.numberMinText}
                onChange={(e) => NUMBER_TYPING.test(e.target.value) && onChange({ ...q, numberMinText: e.target.value })}
              />
            </Field>
            <Field label={tr('o.largestAnswer')} hint={tr('o.optional')}>
              <input
                className={inputClass}
                inputMode="decimal"
                placeholder={tr('o.noLimit2')}
                value={q.numberMaxText}
                onChange={(e) => NUMBER_TYPING.test(e.target.value) && onChange({ ...q, numberMaxText: e.target.value })}
              />
            </Field>
          </div>
        )}
        {q.type === 'DATE' && (
          <div>
            <SectionLabel className="mb-1.5">{tr('o.theClientPicks')}</SectionLabel>
            <Segmented
              label={tr('o.questionValueAsksFor', { value: index + 1 })}
              value={q.dateMode ?? 'DATE'}
              options={DATE_MODE_OPTIONS}
              onChange={(mode) => onChange({ ...q, dateMode: mode })}
            />
          </div>
        )}
        <Field label={tr('o.helpText')} hint={tr('o.optionalShownUnderTheQuestion')}>
          <input className={inputClass} value={q.helpText ?? ''} maxLength={400} onChange={(e) => onChange({ ...q, helpText: e.target.value || null })} />
        </Field>
        <div className="flex items-center justify-between gap-3">
          <span className="text-[14px] font-semibold">{tr('o.required')}</span>
          <Toggle checked={q.required} onChange={(v) => onChange({ ...q, required: v })} label={tr('o.questionValueIsRequired', { value: index + 1 })} />
        </div>
        <div className="flex items-center justify-between gap-3">
          <span>
            <span className="block text-[14px] font-semibold">{tr('o.askedInNewBookings')}</span>
            <span className="block text-[12px] text-text-dimmed">{tr('o.offKeepsPastAnswersBut')}</span>
          </span>
          <Toggle checked={q.active} onChange={(v) => onChange({ ...q, active: v })} label={tr('o.questionValueIsAsked', { value: index + 1 })} />
        </div>
        {earlier.length > 0 && (
          <div className="rounded-xl bg-sunken p-3">
            <Field label={tr('o.showOnlyIf')}>
              <select
                className={inputClass}
                value={q.showIfQuestionId ?? ''}
                onChange={(e) => onChange({ ...q, showIfQuestionId: e.target.value || null, showIfAnswer: null })}
              >
                <option value="">{tr('o.alwaysShow')}</option>
                {earlier.map((e) => (
                  <option key={e.id} value={e.id}>
                    {e.label.trim() || tr('o.untitledQuestion')}
                  </option>
                ))}
              </select>
            </Field>
            {controlling && (
              <div className="mt-3">
                <Field label={tr('o.isAnsweredWith')}>
                  {answerChoices ? (
                    <select className={inputClass} value={q.showIfAnswer ?? ''} onChange={(e) => onChange({ ...q, showIfAnswer: e.target.value || null })}>
                      <option value="">{tr('o.chooseAnAnswer')}</option>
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
        title: tr('o.removeThisQuestion'),
        message: tr('o.ifClientsAlreadyAnsweredIt'),
        confirmLabel: tr('o.removeQuestion'),
        cancelLabel: tr('o.keepIt'),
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
        label: q.label.trim() || tr('o.untitledQuestion'),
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
    if (!name.trim()) return setError(tr('o.pleaseGiveTheSurveyA'));
    for (const [i, q] of questions.entries()) {
      if (!q.label.trim()) return setError(tr('o.questionValueNeedsSomeText', { value: i + 1 }));
      if (HAS_OPTIONS.has(q.type) && optionsOf(q).length < 2) return setError(tr('o.questionValueNeedsAtLeast', { value: i + 1 }));
      if (q.showIfQuestionId && !q.showIfAnswer) return setError(tr('o.questionValueChooseTheAnswer', { value: i + 1 }));
      if (q.type === 'NUMBER') {
        const min = parseNumber(q.numberMinText);
        const max = parseNumber(q.numberMaxText);
        if ((q.numberMinText.trim() && min === null) || (q.numberMaxText.trim() && max === null)) {
          return setError(tr('o.questionValueTheSmallestAnd', { value: i + 1 }));
        }
        if (min !== null && max !== null && min > max) return setError(tr('o.questionValueTheSmallestAnswer', { value: i + 1 }));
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
      title: tr('o.deleteName2', { name: survey.name }),
      message: tr('o.thisCannotBeUndoneA'),
      confirmLabel: tr('o.deleteSurvey'),
      cancelLabel: tr('o.keepIt'),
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
  const usedList = usedBy ? [...usedBy.groups.map((g) => tr('o.groupG', { g })), ...usedBy.links.map((l) => tr('o.linkL', { l })), ...(usedBy.clients > 0 ? [`${usedBy.clients} client${usedBy.clients === 1 ? '' : 's'}`] : []), ...(usedBy.business ? [tr('o.businessDefault')] : [])] : [];

  return (
    <StackSheet title={survey ? tr('o.editSurvey') : tr('o.newSurvey')} subtitle={survey?.name} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4 pb-6">
        <Field label={tr('o.name')} hint={tr('o.onlyYouSeeThis2')}>
          <input className={inputClass} value={name} maxLength={120} onChange={(e) => setName(e.target.value)} placeholder={tr('o.braidsIntake')} />
        </Field>
        <Field label={tr('o.introduction')} hint={tr('o.optionalTextAboveTheQuestions')}>
          <textarea className={`${inputClass} min-h-20 resize-y`} value={intro} maxLength={1000} onChange={(e) => setIntro(e.target.value)} />
        </Field>
        <div>
          <SectionLabel className="mb-1.5">{tr('o.whereItAppears')}</SectionLabel>
          <Segmented label={tr('o.surveyPosition')} value={position} options={POSITION_OPTIONS} onChange={setPosition} />
        </div>
        <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
          <div>
            <div className="text-[14px] font-semibold">{tr('o.turnedOn')}</div>
            <div className="text-[12px] text-text-dimmed">{tr('o.offHidesTheWholeSurvey')}</div>
          </div>
          <Toggle checked={active} onChange={setActive} label={tr('o.surveyIsTurnedOn')} />
        </div>
        {usedList.length > 0 && (
          <div>
            <SectionLabel className="mb-1.5">{tr('o.usedBy')}</SectionLabel>
            <div className="flex flex-wrap gap-1.5">
              {usedList.map((u) => (
                <span key={u} className="rounded-full bg-hover px-2.5 py-1 text-[12px] font-semibold">
                  {u}
                </span>
              ))}
            </div>
          </div>
        )}

        <SectionLabel>{tr('o.questions')}{questions.length})</SectionLabel>
        {questions.length === 0 && <p className="text-[13px] text-text-dimmed">{tr('o.noQuestionsYet')}</p>}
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
          {tr('o.addAQuestion')}
        </Button>

        <div>
          <SectionLabel className="mb-2">{tr('o.previewOnAPhone')}</SectionLabel>
          <div className="mx-auto w-full max-w-[320px] rounded-[28px] border-4 border-hud-border bg-card-bg p-4 shadow-sm" aria-label={tr('o.phonePreviewOfTheSurvey')}>
            <div className="mb-3 text-center text-[11px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{tr('o.aFewQuestions')}</div>
            {preview.questions.length === 0 && !preview.intro ? (
              <p className="py-6 text-center text-[13px] text-text-dimmed">{tr('o.addAQuestionToSee')}</p>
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
          {busy ? tr('o.saving') : survey ? tr('o.saveSurvey') : tr('o.createSurvey')}
        </Button>
        {survey && (
          <div className="grid grid-cols-2 gap-2">
            <Button variant="soft" disabled={busy} onClick={copy}>
              {tr('o.duplicate')}
            </Button>
            <Button variant="danger" disabled={busy} onClick={remove_}>
              {tr('o.delete')}
            </Button>
          </div>
        )}
      </div>
    </StackSheet>
  );
}
