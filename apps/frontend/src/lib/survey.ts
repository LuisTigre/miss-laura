import type { PublicQuestion, SurveyAnswers } from '../api/types';
import { t, lazy } from '../i18n';

export const QUESTION_TYPE_LABEL = lazy({
  SHORT_TEXT: 'o.shortText',
  LONG_TEXT: 'o.longText',
  SINGLE_CHOICE: 'o.pickOne',
  MULTIPLE_CHOICE: 'o.pickSeveral',
  YES_NO: 'o.yesOrNo',
  NUMBER: 'o.number',
  DATE: 'o.date',
} as const);

export const HAS_OPTIONS = new Set<string>(['SINGLE_CHOICE', 'MULTIPLE_CHOICE']);

export const DATE_MODE_LABEL = lazy({
  DATE: 'o.date',
  TIME: 'o.time',
  DATE_TIME: 'o.dateAndTime',
} as const);

/** What a number field accepts while typing: digits, one decimal mark, a leading minus. */
export const NUMBER_TYPING = /^-?\d*([.,]\d*)?$/;

/** The typed number, or null when it is empty or not a number. A comma counts as the decimal mark. */
export function parseNumber(text: string): number | null {
  const trimmed = text.trim().replace(',', '.');
  if (trimmed === '' || trimmed === '-' || trimmed === '.') return null;
  const n = Number(trimmed);
  return Number.isFinite(n) ? n : null;
}

/** "From 1 to 4", "1 or more", "Up to 4", or null when the question has no range. */
export function rangeText(min: number | null | undefined, max: number | null | undefined): string | null {
  const hasMin = min !== null && min !== undefined;
  const hasMax = max !== null && max !== undefined;
  if (hasMin && hasMax) return t('o.fromMinToMax', { min, max });
  if (hasMin) return t('o.minOrMore', { min });
  if (hasMax) return t('o.upToMax', { max });
  return null;
}

/** The answer as the words a condition compares against ("Yes"/"No" for a yes-or-no question). */
export function answerWords(value: string | boolean | string[] | undefined): string[] {
  if (value === undefined) return [];
  if (typeof value === 'boolean') return [value ? t('o.yes') : t('o.no')];
  if (Array.isArray(value)) return value;
  return value.trim() === '' ? [] : [value.trim()];
}

/** Whether a question is on screen for the answers given so far. Mirrors the server's rule, which stays the judge. */
export function isShown(question: PublicQuestion, questions: PublicQuestion[], answers: SurveyAnswers): boolean {
  if (!question.showIfQuestionId) return true;
  const controlling = questions.find((q) => q.id === question.showIfQuestionId);
  if (!controlling || !isShown(controlling, questions, answers) || question.showIfAnswer === null) return false;
  const expected = question.showIfAnswer.trim().toLowerCase();
  return answerWords(answers[question.showIfQuestionId]).some((w) => w.trim().toLowerCase() === expected);
}

export function isAnswered(value: string | boolean | string[] | undefined): boolean {
  return answerWords(value).length > 0;
}

/** The first required question that is shown and still empty, or null when the survey can be submitted. */
export function firstMissing(questions: PublicQuestion[], answers: SurveyAnswers): PublicQuestion | null {
  return questions.find((q) => q.required && isShown(q, questions, answers) && !isAnswered(answers[q.id])) ?? null;
}

/** Only the answers of questions that are shown: a hidden question's old answer is not sent. */
export function visibleAnswers(questions: PublicQuestion[], answers: SurveyAnswers): SurveyAnswers {
  const result: SurveyAnswers = {};
  for (const q of questions) {
    const value = answers[q.id];
    if (isShown(q, questions, answers) && isAnswered(value)) result[q.id] = value;
  }
  return result;
}
