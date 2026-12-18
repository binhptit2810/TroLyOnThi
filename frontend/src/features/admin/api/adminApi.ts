import { apiRequest } from '../../../shared/api/httpClient';
import type { UserRole, UserStatus } from '../../auth/types';
import type { AdminOverview, AdminUserSummary } from '../types';

export function fetchAdminOverview(signal?: AbortSignal): Promise<AdminOverview> {
  return apiRequest<AdminOverview>('/api/v1/admin/overview', { signal });
}

export function fetchAdminUsers(
  params?: { search?: string; role?: UserRole | ''; status?: UserStatus | '' },
  signal?: AbortSignal,
): Promise<AdminUserSummary[]> {
  const query = new URLSearchParams();
  if (params?.search?.trim()) query.set('search', params.search.trim());
  if (params?.role) query.set('role', params.role);
  if (params?.status) query.set('status', params.status);
  const qs = query.toString();
  return apiRequest<AdminUserSummary[]>(`/api/v1/admin/users${qs ? `?${qs}` : ''}`, { signal });
}

export function updateAdminUserStatus(
  userId: number,
  status: UserStatus,
  lockReason?: string,
): Promise<AdminUserSummary> {
  return apiRequest<AdminUserSummary>(`/api/v1/admin/users/${userId}/status`, {
    method: 'PATCH',
    body: { status, lockReason },
  });
}
