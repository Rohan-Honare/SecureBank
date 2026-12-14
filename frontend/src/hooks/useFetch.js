import { useCallback, useEffect, useRef, useState } from 'react';
import { errorMessage } from '../services/api';

/** Loads data when deps change; optionally polls without showing the loader again. */
export default function useFetch(loader, deps = [], interval = 0) {
  const [state, setState] = useState({ data: null, loading: true, error: null });
  const latest = useRef(0);
  const run = useRef(loader);
  run.current = loader;

  const reload = useCallback(async (silent = false) => {
    const id = ++latest.current;
    if (!silent) setState((s) => ({ ...s, loading: true, error: null }));
    try {
      const result = await run.current();
      if (id === latest.current) setState({ data: result, loading: false, error: null });
    } catch (e) {
      if (id === latest.current) setState((s) => ({ data: silent ? s.data : null, loading: false, error: errorMessage(e) }));
    }
  }, []);

  useEffect(() => { reload(); }, deps); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (!interval) return undefined;
    const timer = setInterval(() => reload(true), interval);
    return () => clearInterval(timer);
  }, [interval, reload]);

  return { ...state, reload };
}
