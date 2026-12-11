export type UserRole = 'STUDENT' | 'ADMIN';
export type UserStatus = 'ACTIVE' | 'DISABLED';

export interface UserProfile {
  id: number;
  email: string;
  displayName: string;
  role: UserRole;
  status: UserStatus;
}

export interface RegisterPayload {
  displayName: string;
  email: string;
  password: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}
