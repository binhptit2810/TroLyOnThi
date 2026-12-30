import { useCallback, useEffect, useState } from 'react';
import { apiRequest } from '../../shared/api/httpClient';

export interface Streak {
  current: number;
  best: number;
  studiedToday: boolean;
  today: string;
  lastSevenDays: string[];
}

export const getStreak = (signal: AbortSignal) => apiRequest<Streak>('/api/v1/study-streak', { signal });

export function useStudyStreak(active = true) {
  const [streak, setStreak] = useState<Streak>();
  const [failed, setFailed] = useState(false);
  const [revision, setRevision] = useState(0);
  const refresh = useCallback(() => setRevision(n => n + 1), []);

  useEffect(() => {
    if (!active) return;
    let timer: number | undefined;
    const controller = new AbortController();
    const { signal } = controller;
    setFailed(false);
    getStreak(signal).then(data => {
      if (signal.aborted) return;
      setStreak(data);
      // Day boundaries follow the server's Vietnamese calendar, even abroad.
      const tomorrow = Date.parse(data.today + 'T00:00:00+07:00') + 86_400_000;
      const remaining = tomorrow - Date.now() + 1000;
      timer = window.setTimeout(refresh, remaining > 0 ? Math.min(remaining, 86_401_000) : 60_000);
    }).catch(() => {
      if (!signal.aborted) {
        setStreak(undefined);
        setFailed(true);
      }
    });

    const resume = () => { if (!document.hidden) refresh(); };
    document.addEventListener('visibilitychange', resume);
    window.addEventListener('study-completed', refresh);
    return () => {
      controller.abort();
      window.clearTimeout(timer);
      document.removeEventListener('visibilitychange', resume);
      window.removeEventListener('study-completed', refresh);
    };
  }, [active, revision, refresh]);

  return { streak, failed, refresh };
}
