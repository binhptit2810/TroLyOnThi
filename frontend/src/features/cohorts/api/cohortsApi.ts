import { apiRequest } from '../../../shared/api/httpClient';
import type { CohortSummary } from '../types';

export function listMyCohorts(signal?: AbortSignal): Promise<CohortSummary[]> {
  return apiRequest<CohortSummary[]>('/api/v1/cohorts', { signal });
}

export function createCohort(payload: {
  name: string;
  subjectName: string;
}): Promise<CohortSummary> {
  return apiRequest<CohortSummary>('/api/v1/cohorts', {
    method: 'POST',
    body: payload,
  });
}

export function joinCohort(joinCode: string): Promise<CohortSummary> {
  return apiRequest<CohortSummary>('/api/v1/cohorts/join', {
    method: 'POST',
    body: { joinCode },
  });
}

export function leaveCohort(cohortId: number): Promise<void> {
  return apiRequest<void>(`/api/v1/cohorts/${cohortId}/leave`, {
    method: 'DELETE',
  });
}

export function deleteCohort(cohortId: number): Promise<void> {
  return apiRequest<void>(`/api/v1/cohorts/${cohortId}`, {
    method: 'DELETE',
  });
}
