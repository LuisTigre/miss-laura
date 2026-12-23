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

export function currentLang(): Lang {
  return isLang(i18n.language) ? i18n.language : 'en';
}

export function dateLocale(): Locale {
  return DATE_LOCALES[currentLang()];
}

/** The BCP 47 tag for Intl formatters. */
export function intlTag(): string {
  return { en: 'en-GB', pt: 'pt-PT', pl: 'pl-PL' }[currentLang()];
}

export function setLanguage(lang: Lang): void {
  try {
    localStorage.setItem(STORAGE_KEY, lang);
  } catch {
    // Not remembered, but still switched for this visit.
  }
  void i18n.changeLanguage(lang);
}

i18n.on('languageChanged', (lang) => {
  document.documentElement.lang = lang;
});

void i18n.use(initReactI18next).init({
  resources: { en: { translation: en }, pt: { translation: ptDict }, pl: { translation: plDict } },
  lng: detectLanguage(),
  fallbackLng: 'en',
  interpolation: { escapeValue: false },
  returnNull: false,
});

document.documentElement.lang = currentLang();

export default i18n;

/** Translate outside React too (module helpers). The app remounts its pages when the language changes, so this stays current. */
export const t = i18n.t.bind(i18n) as typeof i18n.t;
