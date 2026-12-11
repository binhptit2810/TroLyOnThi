import { apiRequest } from '../../../shared/api/httpClient';
import type { AdminOverview } from '../types';

export function fetchAdminOverview(signal?: AbortSignal): Promise<AdminOverview> {
  return apiRequest<AdminOverview>('/api/v1/admin/overview', { signal });
}
