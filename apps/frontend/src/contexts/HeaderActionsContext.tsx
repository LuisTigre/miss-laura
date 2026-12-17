import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';

/** The "+" action a page puts in the header (top bar on phones, header on desktop). */
export interface HeaderAction {
  label: string;
  onClick: () => void;
}

interface HeaderActionsValue {
  action: HeaderAction | null;
  setAction: (action: HeaderAction | null) => void;
}

const HeaderActionsContext = createContext<HeaderActionsValue | undefined>(undefined);

export function HeaderActionsProvider({ children }: { children: ReactNode }) {
  const [action, setActionState] = useState<HeaderAction | null>(null);
  const setAction = useCallback((next: HeaderAction | null) => setActionState(next), []);
  const value = useMemo(() => ({ action, setAction }), [action, setAction]);
  return <HeaderActionsContext.Provider value={value}>{children}</HeaderActionsContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useHeaderActionValue(): HeaderAction | null {
  const context = useContext(HeaderActionsContext);
  if (!context) throw new Error('useHeaderActionValue must be used within a HeaderActionsProvider');
  return context.action;
}

/** Registers this page's "+" action for as long as the page is mounted. The latest onClick is always used. */
// eslint-disable-next-line react-refresh/only-export-components
export function useHeaderAction(label: string, onClick: () => void) {
  const context = useContext(HeaderActionsContext);
  if (!context) throw new Error('useHeaderAction must be used within a HeaderActionsProvider');
  const { setAction } = context;
  const latest = useRef(onClick);
  useEffect(() => {
    latest.current = onClick;
  });
  useEffect(() => {
    setAction({ label, onClick: () => latest.current() });
    return () => setAction(null);
  }, [label, setAction]);
}
