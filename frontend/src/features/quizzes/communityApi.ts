import { apiRequest } from '../../shared/api/httpClient';
import type { Receipt } from '../cohorts/api/bankApi';
import type { Question, QuizSummary } from './quizApi';

export interface Published {
  id: number;
  title: string;
  count: number;
  publishedAt: string;
}

export interface Submission {
  id: number;
  quizId: number;
  title: string;
  status: Receipt['status'];
  revision: number;
  feedback: string | null;
  editable: Question[] | null;
}

const base = '/api/v1/community';
export const withdraw = (id: number) => apiRequest<void>(base + '/submissions/' + id, { method: 'DELETE' });
export const submissions = (signal: AbortSignal) =>
  apiRequest<Submission[]>(base + '/submissions', { signal });
export const shareQuiz = (quizId: number) =>
  apiRequest<Submission>(base + '/submissions', { method: 'POST', body: { quizId, confirmed: true } });
export const reviseQuiz = (item: Submission, title: string, questions: Question[]) =>
  apiRequest<Submission>(base + '/submissions/' + item.id, {
    method: 'PUT', body: { title, revision: item.revision, draft: { questions } },
  });
export const browse = (search: string, page: number, signal: AbortSignal) =>
  apiRequest<{ items: Published[]; total: number; pages: number }>(
    base + '/sets?' + new URLSearchParams({ search, page: String(page) }), { signal });
export const preview = (id: number, signal: AbortSignal) =>
  apiRequest<Question[]>(base + '/sets/' + id, { signal });
export const openCommunity = (id: number, signal: AbortSignal) =>
  apiRequest<QuizSummary>(base + '/sets/' + id + '/open', { method: 'POST', signal });
