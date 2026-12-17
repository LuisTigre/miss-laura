import { useCallback, useEffect, useRef, useState } from 'react';
import { errorMessage } from '../lib/errors';

export interface AsyncState<T> {
  /** The latest answer; kept while a newer request is loading so the screen does not flash empty. */
  data: T | undefined;
  error: string | null;
  loading: boolean;
  reload: () => void;
}

interface Settled<T> {
  request: string;
  data: T | undefined;
  error: string | null;
}

/**
 * Runs {@code load} on mount and whenever {@code key} changes, ignoring answers that arrive late.
 * {@code key} is a string so callers decide what counts as "a different request".
 */
export function useAsync<T>(load: () => Promise<T>, key: string): AsyncState<T> {
  const [settled, setSettled] = useState<Settled<T> | null>(null);
  const [tick, setTick] = useState(0);
  const loadRef = useRef(load);
  useEffect(() => {
    loadRef.current = load;
  });

  const request = `${key}#${tick}`;
  useEffect(() => {
    let cancelled = false;
    loadRef.current().then(
      (data) => {
        if (!cancelled) setSettled({ request, data, error: null });
      },
      (error) => {
        if (!cancelled) setSettled((prev) => ({ request, data: prev?.data, error: errorMessage(error) }));
      },
    );
    return () => {
      cancelled = true;
    };
  }, [request]);

  const reload = useCallback(() => setTick((t) => t + 1), []);
  const loading = settled?.request !== request;
  return { data: settled?.data, error: loading ? null : (settled?.error ?? null), loading, reload };
}
