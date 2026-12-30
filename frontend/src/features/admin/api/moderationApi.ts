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
  origin: Receipt['origin'];
  submittedAt: string;
  question: Question;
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

const base = '/api/v1/admin/bank';
export const reviewQueue = (page: number, status: Receipt['status'], search: string, signal: AbortSignal) =>
  apiRequest<Page<Item>>(base + '/review?' + new URLSearchParams({ page: String(page), status, search }), { signal });
export const reportsQueue = (page: number, signal: AbortSignal) =>
  apiRequest<Page<Item>>(base + '/reports?page=' + page, { signal });
export const reportHistory = (page: number, signal: AbortSignal) =>
  apiRequest<Page<Handled>>(base + '/reports/history?page=' + page, { signal });
export const review = (item: Item, decision: Decision, feedback?: string) =>
  apiRequest<void>(base + '/review/' + item.id, {
    method: 'POST', body: { decision, revision: item.revision, feedback },
  });
export const resolve = (item: Item, resolution: Resolution, question?: Question) =>
  apiRequest<void>(base + '/reports/' + item.id, {
    method: 'POST', body: { resolution, revision: item.revision, latestReportId: item.reports[0].id, question },
  });
