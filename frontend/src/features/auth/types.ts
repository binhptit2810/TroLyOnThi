export type UserRole = 'STUDENT' | 'ADMIN';
export type UserStatus = 'ACTIVE' | 'DISABLED';

export interface UserProfile {
  id: number;
  email: string;
  displayName: string;
  avatarUrl: string | null;
  role: UserRole;
  status: UserStatus;
  emailVerified: boolean;
  hasPassword: boolean;
  linkedProviders: string[];
}

export interface RegisterPayload {
  policyVersion: string;
  displayName: string;
  email: string;
  password: string;
}

export interface AdminChallenge {
  passkeyOptions?: string | null;
  setupKey: string | null;
  backupCodes: string[];
}

export interface LoginPayload {
  passkey?: string;
  code?: string;
  email: string;
  password: string;
}

export interface VerifyEmailPayload {
  email: string;
  otp: string;
}

export interface ResendOtpPayload {
  email: string;
}

export interface ForgotPasswordPayload {
  email: string;
}

export interface ResetPasswordPayload {
  email: string;
  otp: string;
  newPassword: string;
}

export interface OtpDispatchResponse {
  message: string;
  cooldownSeconds: number;
  expiresInSeconds: number;
}

export interface MessageResponse {
  message: string;
}

export interface OAuthProvidersConfig {
  googleEnabled: boolean;
  googleAuthorizeUrl: string;
  googleLinkUrl: string;
}

export interface LinkChallengeInfo {
  provider: string;
  email: string;
  googleEmail: string;
  targetEmailVerified: boolean;
  expiresAt: string;
  message: string;
}

export interface ConfirmAccountLinkPayload {
  linkToken: string;
  password: string;
}

export interface AuthMethodItem {
  provider: string;
  email: string | null;
  linkedAt: string;
}

export interface AccountAuthMethods {
  userId: number;
  email: string;
  displayName: string;
  avatarUrl: string | null;
  emailVerified: boolean;
  hasPassword: boolean;
  googleLinked: boolean;
  googleEmail: string | null;
  googleEnabled: boolean;
  canUnlinkGoogle: boolean;
  providers: AuthMethodItem[];
}

export interface SetPasswordPayload {
  currentPassword?: string;
  otp?: string;
  newPassword: string;
}
