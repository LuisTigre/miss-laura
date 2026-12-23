import axios from 'axios';
import { t } from '../i18n';
import { serverText } from '../i18n/server';

/** A message that is safe and friendly to show: the API's own message when it sent one. */
export function errorMessage(error: unknown, fallback = t('o.somethingWentWrongPleaseTry')): string {
  if (axios.isAxiosError(error)) {
    const message = (error.response?.data as { message?: string } | undefined)?.message;
    if (message) return serverText(message);
    if (!error.response) return t('o.couldNotReachTheServer');
  }
  return fallback;
}

export function errorStatus(error: unknown): number | undefined {
  return axios.isAxiosError(error) ? error.response?.status : undefined;
}
