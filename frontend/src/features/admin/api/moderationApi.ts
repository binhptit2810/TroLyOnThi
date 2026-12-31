import { apiRequest } from '../../../shared/api/httpClient';
import type { Receipt } from '../../cohorts/api/bankApi';
import type { Question } from '../../quizzes/quizApi';

export interface Item {
  id: number;
  revision: number;
  cohort: string;
  subject: string;
  chapter: string;
  author: string;
  canReceiveFeedback: boolean;
  origin: Receipt['origin'] | 'PERSONAL';
  submittedAt: string;
  questions: Question[];
  reports: { id: number; reason: string; createdAt: string }[];
}

export interface Page<T> { items: T[]; total: number; pages: number }
export type Resolution = 'EDIT' | 'HIDE' | 'KEEP';
export type Decision = 'PUBLISH' | 'REQUEST_CHANGES';
export interface Handled {
  id: number;
  cohort: string;
  chapter: string;
  prompt: string;
  reason: string;
  resolution: Resolution;
  resolvedAt: string;
}

const base = (cohortId: number | undefined) => cohortId === undefined
  ? '/api/v1/admin/bank' : '/api/v1/cohorts/' + cohortId + '/bank';
export const reviewQueue = (cohortId: number | undefined, page: number, status: Receipt['status'], search: string, signal: AbortSignal) =>
  apiRequest<Page<Item>>(base(cohortId) + '/review?' + new URLSearchParams({ page: String(page), status, search }), { signal });
export const reportsQueue = (cohortId: number | undefined, page: number, signal: AbortSignal) =>
  apiRequest<Page<Item>>(base(cohortId) + '/reports?page=' + page, { signal });
export const reportHistory = (cohortId: number | undefined, page: number, signal: AbortSignal) =>
  apiRequest<Page<Handled>>(base(cohortId) + '/reports/history?page=' + page, { signal });
export const review = (cohortId: number | undefined, item: Item, decision: Decision, feedback?: string) =>
  apiRequest<void>(base(cohortId) + '/review/' + item.id, {
    method: 'POST', body: { decision, revision: item.revision, feedback },
  });
export const resolve = (cohortId: number | undefined, item: Item, resolution: Resolution, question?: Question) =>
  apiRequest<void>(base(cohortId) + '/reports/' + item.id, {
    method: 'POST', body: { resolution, revision: item.revision, latestReportId: item.reports[0].id, question },
  });
