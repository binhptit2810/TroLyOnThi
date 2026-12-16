import { apiRequest } from '../../../shared/api/httpClient';
import type {
  AccountAuthMethods,
  OtpDispatchResponse,
  SetPasswordPayload,
  UserProfile,
} from '../../auth/types';

export function fetchAccountAuthMethods(signal?: AbortSignal): Promise<AccountAuthMethods> {
  return apiRequest<AccountAuthMethods>('/api/v1/account/auth-methods', { signal });
}

export function sendSetPasswordOtp(): Promise<OtpDispatchResponse> {
  return apiRequest<OtpDispatchResponse>('/api/v1/account/reauth-otp', {
    method: 'POST',
  });
}

export function setOrChangeAccountPassword(payload: SetPasswordPayload): Promise<UserProfile> {
  return apiRequest<UserProfile>('/api/v1/account/password', {
    method: 'POST',
    body: payload,
  });
}

export function unlinkGoogleAccount(currentPassword: string): Promise<AccountAuthMethods> {
  return apiRequest<AccountAuthMethods>('/api/v1/account/providers/google/unlink', {
    method: 'POST',
    body: { currentPassword },
  });
}
