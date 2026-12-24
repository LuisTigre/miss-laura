import { useTranslation } from 'react-i18next';
import { currentLang, LANGUAGES, setLanguage, type Lang } from '../../i18n';

/** EN / PT / PL. The choice is remembered on this device. */
export default function LanguageSwitcher({ className = '' }: { className?: string }) {
  const { i18n, t } = useTranslation();
  return (
    <label className={`relative flex h-10 shrink-0 items-center rounded-full text-text-dimmed hover:bg-hover hover:text-text-main ${className}`}>
      <span className="material-symbols-outlined pointer-events-none absolute left-2 text-[18px]">language</span>
      <select
        aria-label={t('common.language')}
        value={i18n.language ? currentLang() : 'en'}
        onChange={(e) => setLanguage(e.target.value as Lang)}
        className="h-10 cursor-pointer appearance-none rounded-full bg-transparent pl-8 pr-2 text-[13px] font-bold focus:outline-none"
      >
        {LANGUAGES.map((l) => (
          <option key={l.value} value={l.value}>
            {l.short}
          </option>
        ))}
      </select>
    </label>
  );
}
