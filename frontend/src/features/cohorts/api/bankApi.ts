import { apiRequest } from '../../../shared/api/httpClient';
import type { Question, QuizSummary } from '../../quizzes/quizApi';

export interface BankSet {
  key: string;
  chapter: string;
  number: number;
  count: number;
}

export interface Bank {
  chapters: string[];
  sets: BankSet[];
}

export interface Receipt {
  id: number;
  chapter: string;
  prompt: string;
  status: 'PENDING' | 'PUBLISHED' | 'NEEDS_REVISION' | 'HIDDEN';
  submittedAt: string;
  feedback: string | null;
  revision: number;
  origin: 'MANUAL' | 'AI';
  editable: Question | null;
}

export interface Contribution {
  chapter: string;
  question: Question;
  lecture?: { courseId: number; chapterId: number };
}

const bank = (cohortId: number) => '/api/v1/cohorts/' + cohortId + '/bank';
export const loadBank = (id: number, chapter: string, signal: AbortSignal) =>
  apiRequest<Bank>(bank(id) + '?chapter=' + encodeURIComponent(chapter), { signal });
export const loadContributions = (id: number, signal: AbortSignal) =>
  apiRequest<Receipt[]>(bank(id) + '/contributions', { signal });
export const contribute = (id: number, body: Contribution) =>
  apiRequest<Receipt>(bank(id) + '/contributions', { method: 'POST', body });
export const reviseContribution = (id: number, item: Receipt, chapter: string, question: Question) =>
  apiRequest<Receipt>(bank(id) + '/contributions/' + item.id, {
    method: 'PUT', body: { revision: item.revision, chapter, question },
  });
export const reportQuestion = (id: number | null, quizId: number, index: number, reason: string) =>
  apiRequest<void>((id === null ? '/api/v1/community' : bank(id)) + '/quizzes/' + quizId + '/questions/' + index + '/reports', {
    method: 'POST', body: { reason },
  });
export const openSet = (id: number, key: string) =>
  apiRequest<QuizSummary>(bank(id) + '/sets/' + encodeURIComponent(key), { method: 'POST' });
