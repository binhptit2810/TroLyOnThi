import { apiRequest } from '../../../shared/api/httpClient';
import type { LoginPayload, RegisterPayload, UserProfile } from '../types';

export function registerAccount(payload: RegisterPayload): Promise<UserProfile> {
  return apiRequest<UserProfile>('/api/v1/auth/register', {
    method: 'POST',
    body: payload,
  });
}

export function loginAccount(payload: LoginPayload): Promise<UserProfile> {
  return apiRequest<UserProfile>('/api/v1/auth/login', {
    method: 'POST',
    body: payload,
  });
}

export function logoutAccount(): Promise<void> {
  return apiRequest<void>('/api/v1/auth/logout', {
    method: 'POST',
  });
}

export function fetchCurrentUser(): Promise<UserProfile> {
  return apiRequest<UserProfile>('/api/v1/auth/me');
}
