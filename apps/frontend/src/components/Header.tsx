import { useAuth } from '../contexts/AuthContext';
import { useHeaderActionValue } from '../contexts/HeaderActionsContext';
import { useTheme } from '../hooks/useTheme';
import { useMe } from '../contexts/MeContext';
import { t } from '../i18n';
import LanguageSwitcher from './ui/LanguageSwitcher';

/** Top bar: desktop shows the brand and account actions, mobile shows the page title. The page's "+" action sits on the right. */
export default function Header({ title }: { title: string }) {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const action = useHeaderActionValue();
  const me = useMe();

  return (
    <header className="flex h-14 shrink-0 items-center justify-between border-b border-hud-border bg-card-bg px-4 pt-[env(safe-area-inset-top)]">
      <div className="flex items-center gap-3">
        {me?.business?.logoUrl && (
          <img src={me.business.logoUrl} alt="" className="hidden h-8 w-8 rounded-lg border border-hud-border object-cover md:block" />
        )}
        <span className="hidden md:inline font-display text-lg font-extrabold tracking-tight text-brand">{me?.business?.name ?? 'Miss Laura'}</span>
        <span className="md:hidden font-display text-base font-bold">{title}</span>
      </div>
      <div className="flex items-center gap-1">
        {me?.admin && (
          <a href="/admin" className="hidden md:inline mr-2 text-xs font-bold text-brand hover:underline">
            Admin
          </a>
        )}
        <span className="hidden md:inline mr-2 text-xs text-text-dimmed">{user?.email}</span>
        {action && (
          <button
            type="button"
            onClick={action.onClick}
            aria-label={action.label}
            title={action.label}
            className="mr-1 flex h-9 items-center justify-center gap-1.5 rounded-full bg-brand px-0 text-on-brand transition-opacity hover:opacity-90 max-md:w-9 md:px-4"
          >
            <span className="material-symbols-outlined text-[20px] leading-none">add</span>
            <span className="hidden text-[13px] font-bold md:inline">{action.label}</span>
          </button>
        )}
        <LanguageSwitcher />
        <button
          onClick={toggleTheme}
          className="rounded-lg p-2 text-text-dimmed hover:text-text-main hover:bg-hover"
          aria-label={t('o.toggleTheme')}
        >
          <span className="material-symbols-outlined text-[20px]">{theme === 'light' ? 'dark_mode' : 'light_mode'}</span>
        </button>
        <button
          onClick={logout}
          className="rounded-lg p-2 text-text-dimmed hover:text-text-main hover:bg-hover"
          aria-label={t('o.signOut')}
        >
          <span className="material-symbols-outlined text-[20px]">logout</span>
        </button>
      </div>
    </header>
  );
}
