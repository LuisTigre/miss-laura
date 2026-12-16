import { useAuth } from '../contexts/AuthContext';
import { useTheme } from '../hooks/useTheme';

/** Top bar: desktop shows the brand and account actions, mobile shows the page title. */
export default function Header({ title }: { title: string }) {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();

  return (
    <header className="flex h-14 shrink-0 items-center justify-between border-b border-hud-border bg-card-bg px-4 pt-[env(safe-area-inset-top)]">
      <div className="flex items-center gap-3">
        <span className="hidden md:inline font-display text-lg font-extrabold tracking-tight text-brand">Miss Laura</span>
        <span className="md:hidden font-display text-base font-bold">{title}</span>
      </div>
      <div className="flex items-center gap-1">
        <span className="hidden md:inline mr-2 text-xs text-text-dimmed">{user?.email}</span>
        <button
          onClick={toggleTheme}
          className="rounded-lg p-2 text-text-dimmed hover:text-text-main hover:bg-white/[0.04]"
          aria-label="Toggle theme"
        >
          <span className="material-symbols-outlined text-[20px]">{theme === 'light' ? 'dark_mode' : 'light_mode'}</span>
        </button>
        <button
          onClick={logout}
          className="rounded-lg p-2 text-text-dimmed hover:text-text-main hover:bg-white/[0.04]"
          aria-label="Sign out"
        >
          <span className="material-symbols-outlined text-[20px]">logout</span>
        </button>
      </div>
    </header>
  );
}
