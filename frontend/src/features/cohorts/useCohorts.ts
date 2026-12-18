import { useCallback, useEffect, useState } from 'react';
import { useLocation, useOutletContext } from 'react-router-dom';
import { ApiError } from '../../shared/api/httpClient';
import { listMyCohorts } from './api/cohortsApi';
import type { CohortSummary } from './types';

export function useCohorts() {
  const { pathname } = useLocation();
  const refreshOnEntry = pathname === '/study-together' || pathname === '/question-bank' ? pathname : null;
  const [cohorts, setCohorts] = useState<CohortSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadCohorts = useCallback(async (signal?: AbortSignal) => {
    setLoading(true);
    setError(null);
    try {
      const items = await listMyCohorts(signal);
      if (!signal?.aborted) setCohorts(items);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setError(
        err instanceof ApiError
          ? err.message
          : 'Không thể tải danh sách lớp học phần. Vui lòng thử lại.',
      );
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadCohorts(controller.signal);
    return () => controller.abort();
  }, [loadCohorts, refreshOnEntry]);

  return { cohorts, setCohorts, loading, error, loadCohorts };
}

export function useStudentCohorts() {
  return useOutletContext<ReturnType<typeof useCohorts>>();
}
