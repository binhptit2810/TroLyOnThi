import { apiRequest } from '../../../shared/api/httpClient';
import type {
  ForgotPasswordPayload,
  LoginPayload,
  MessageResponse,
  OtpDispatchResponse,
  RegisterPayload,
  ResendOtpPayload,
  ResetPasswordPayload,
  UserProfile,
  VerifyEmailPayload,
} from '../types';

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

export function loginAdminAccount(payload: LoginPayload): Promise<UserProfile> {
  return apiRequest<UserProfile>('/api/v1/auth/admin/login', {
    method: 'POST',
    body: payload,
  });
}

export function verifyEmailOtp(payload: VerifyEmailPayload): Promise<UserProfile> {
  return apiRequest<UserProfile>('/api/v1/auth/verify-email', {
    method: 'POST',
    body: payload,
  });
}

export function resendVerificationOtp(payload: ResendOtpPayload): Promise<OtpDispatchResponse> {
  return apiRequest<OtpDispatchResponse>('/api/v1/auth/resend-otp', {
    method: 'POST',
    body: payload,
  });
}

export function requestPasswordReset(payload: ForgotPasswordPayload): Promise<OtpDispatchResponse> {
  return apiRequest<OtpDispatchResponse>('/api/v1/auth/forgot-password', {
    method: 'POST',
    body: payload,
  });
}

export function resetPasswordWithOtp(payload: ResetPasswordPayload): Promise<MessageResponse> {
  return apiRequest<MessageResponse>('/api/v1/auth/reset-password', {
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
