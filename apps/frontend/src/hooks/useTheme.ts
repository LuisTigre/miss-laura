import { useCallback, useSyncExternalStore } from 'react';

export type Theme = 'dark' | 'light';

const STORAGE_KEY = 'ml_theme';
const EVENT = 'ml-theme-change';

/** The saved choice, else the device's preference. */
function read(): Theme {
  const saved = localStorage.getItem(STORAGE_KEY);
  if (saved === 'light' || saved === 'dark') return saved;
  return window.matchMedia?.('(prefers-color-scheme: light)').matches ? 'light' : 'dark';
}

/** Puts the saved theme on <html> (class "light"); call once at startup. */
export function applyStoredTheme() {
  document.documentElement.classList.toggle('light', read() === 'light');
}

function subscribe(cb: () => void) {
  window.addEventListener(EVENT, cb);
  window.addEventListener('storage', cb);
  return () => {
    window.removeEventListener(EVENT, cb);
    window.removeEventListener('storage', cb);
  };
}

export function useTheme() {
  const theme = useSyncExternalStore(subscribe, read, () => 'dark' as Theme);

  const setTheme = useCallback((next: Theme) => {
    localStorage.setItem(STORAGE_KEY, next);
    document.documentElement.classList.toggle('light', next === 'light');
    window.dispatchEvent(new Event(EVENT));
  }, []);

  const toggleTheme = useCallback(() => setTheme(read() === 'light' ? 'dark' : 'light'), [setTheme]);

  return { theme, setTheme, toggleTheme };
}
