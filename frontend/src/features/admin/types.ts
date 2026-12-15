import type { UserRole, UserStatus } from '../auth/types';

export interface AdminOverview {
  totalStudentAccounts: number;
  activeStudentAccounts: number;
  totalAdminAccounts: number;
  totalCourses: number;
  totalChapters: number;
  totalCohorts: number;
}

export interface AdminUserSummary {
  id: number;
  email: string;
  displayName: string;
  role: UserRole;
  status: UserStatus;
  emailVerified: boolean;
  courseCount: number;
  cohortCount: number;
  createdAt: string;
}
