import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import { enGB, pl, pt } from 'date-fns/locale';
import type { Locale } from 'date-fns';
import en from './locales/en.json';
import ptDict from './locales/pt.json';
import plDict from './locales/pl.json';

export type Lang = 'en' | 'pt' | 'pl';

export const LANGUAGES: { value: Lang; label: string; short: string }[] = [
  { value: 'en', label: 'English', short: 'EN' },
  { value: 'pt', label: 'Português', short: 'PT' },
  { value: 'pl', label: 'Polski', short: 'PL' },
];

const STORAGE_KEY = 'lang';
const DATE_LOCALES: Record<Lang, Locale> = { en: enGB, pt, pl };

const isLang = (value: string | null | undefined): value is Lang => value === 'en' || value === 'pt' || value === 'pl';

/** The visitor's own choice on this device, else the first of the phone's languages we have, else English. */
export function detectLanguage(): Lang {
  try {
    const stored = localStorage.getItem(STORAGE_KEY);
    if (isLang(stored)) return stored;
  } catch {
    // Storage can be blocked (private mode): fall through to the phone's language.
  }
  for (const tag of navigator.languages ?? [navigator.language]) {
    const base = tag?.toLowerCase().split('-')[0];
    if (isLang(base)) return base;
  }
  return 'en';
}

/** Portuguese runs as pt-PT inside i18next: plain "pt" takes Brazilian plural rules, where 0 is singular. */
const i18nCode = (lang: Lang): string => (lang === 'pt' ? 'pt-PT' : lang);

export function currentLang(): Lang {
  const base = (i18n.language ?? '').split('-')[0];
  return isLang(base) ? base : 'en';
}

export function dateLocale(): Locale {
  return DATE_LOCALES[currentLang()];
}

/** The BCP 47 tag for Intl formatters. */
export function intlTag(): string {
  return { en: 'en-GB', pt: 'pt-PT', pl: 'pl-PL' }[currentLang()];
}

/** True once someone picked a language on this device (with the button or from their own link). */
export function hasSavedLanguage(): boolean {
  try {
    return localStorage.getItem(STORAGE_KEY) !== null;
  } catch {
    return false;
  }
}

/** Switches to a language a link names (an invitation, a reset email), unless one was already picked here. */
export function adoptLanguage(lang: string | null | undefined): void {
  const base = (lang ?? '').slice(0, 2);
  if (!hasSavedLanguage() && isLang(base) && base !== currentLang()) setLanguage(base);
}

export function setLanguage(lang: Lang): void {
  try {
    localStorage.setItem(STORAGE_KEY, lang);
  } catch {
    // Not remembered, but still switched for this visit.
  }
  void i18n.changeLanguage(i18nCode(lang));
}

i18n.on('languageChanged', () => {
  document.documentElement.lang = currentLang();
});

void i18n.use(initReactI18next).init({
  resources: { en: { translation: en }, 'pt-PT': { translation: ptDict }, pl: { translation: plDict } },
  lng: i18nCode(detectLanguage()),
  fallbackLng: 'en',
  interpolation: { escapeValue: false },
  returnNull: false,
});

document.documentElement.lang = currentLang();

export default i18n;

/** Translate outside React too (module helpers). The app remounts its pages when the language changes, so this stays current. */
export const t = i18n.t.bind(i18n) as typeof i18n.t;

/**
 * Module-level labels (status names, weekdays, menu items) hold dictionary keys; reading one through this wrapper gives
 * its text in the current language at the moment it is read. Values that are not keys come back unchanged.
 */
export function lazy<T>(value: T): T {
  if (value === null || typeof value !== 'object') return value;
  return new Proxy(value as object, {
    get(target, prop, receiver) {
      const v = Reflect.get(target, prop, receiver);
      if (typeof v === 'string') return i18n.exists(v) ? i18n.t(v) : v;
      if (v !== null && typeof v === 'object') return lazy(v);
      return v;
    },
  }) as T;
}
