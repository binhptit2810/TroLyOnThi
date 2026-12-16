import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { ApiError } from '../../../shared/api/httpClient';
import {
  confirmAccountLink,
  fetchCurrentUser,
  loginAccount,
  loginAdminAccount,
  logoutAccount,
  registerAccount,
  verifyEmailOtp,
} from '../api/authApi';
import type {
  ConfirmAccountLinkPayload,
  LoginPayload,
  RegisterPayload,
  UserProfile,
  VerifyEmailPayload,
} from '../types';

interface AuthContextValue {
  user: UserProfile | null;
  isLoading: boolean;
  sessionError: string | null;
  login: (payload: LoginPayload) => Promise<UserProfile>;
  adminLogin: (payload: LoginPayload) => Promise<UserProfile>;
  register: (payload: RegisterPayload) => Promise<UserProfile>;
  verifyEmail: (payload: VerifyEmailPayload) => Promise<UserProfile>;
  completeAccountLink: (payload: ConfirmAccountLinkPayload) => Promise<UserProfile>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [sessionError, setSessionError] = useState<string | null>(null);

  const refreshUser = useCallback(async () => {
    setSessionError(null);
    try {
      const profile = await fetchCurrentUser();
      setUser(profile);
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) {
        setUser(null);
      } else {
        setUser(null);
        setSessionError(
          err instanceof Error
            ? err.message
            : 'Không thể kiểm tra phiên đăng nhập lúc này.',
        );
      }
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void refreshUser();
  }, [refreshUser]);

  const login = useCallback(async (payload: LoginPayload) => {
    const profile = await loginAccount(payload);
    setUser(profile);
    setSessionError(null);
    return profile;
  }, []);

  const adminLogin = useCallback(async (payload: LoginPayload) => {
    const profile = await loginAdminAccount(payload);
    setUser(profile);
    setSessionError(null);
    return profile;
  }, []);

  const register = useCallback(async (payload: RegisterPayload) => {
    return registerAccount(payload);
  }, []);

  const verifyEmail = useCallback(async (payload: VerifyEmailPayload) => {
    const profile = await verifyEmailOtp(payload);
    setUser(profile);
    setSessionError(null);
    return profile;
  }, []);

  const completeAccountLink = useCallback(async (payload: ConfirmAccountLinkPayload) => {
    const profile = await confirmAccountLink(payload);
    setUser(profile);
    setSessionError(null);
    return profile;
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutAccount();
    } finally {
      setUser(null);
    }
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      sessionError,
      login,
      adminLogin,
      register,
      verifyEmail,
      completeAccountLink,
      logout,
      refreshUser,
    }),
    [
      user,
      isLoading,
      sessionError,
      login,
      adminLogin,
      register,
      verifyEmail,
      completeAccountLink,
      logout,
      refreshUser,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}
