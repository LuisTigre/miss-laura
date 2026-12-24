import { t } from '../i18n';

export const MIN_PASSWORD = 8;
export const MAX_PASSWORD = 72;

/** What is wrong with a new password and its repeat, or null when they can be used. */
export function passwordProblem(password: string, repeat: string): string | null {
  if (password.length < MIN_PASSWORD) return t('account.tooShort', { count: MIN_PASSWORD });
  if (password.length > MAX_PASSWORD) return t('account.tooLong');
  if (password !== repeat) return t('account.noMatch');
  return null;
}
