import { apiRequest } from '../../shared/api/httpClient';
import type { Question, QuizSummary } from './quizApi';

export interface Practice {
  quiz: QuizSummary;
  submissionId: string;
  questions: Pick<Question, 'prompt' | 'options'>[];
}

export interface Attempt {
  id: number;
  quiz: QuizSummary;
  submittedAt: string;
  correctCount: number;
  score: number;
}

export interface Result {
  attempt: Attempt;
  answers: number[];
  questions: Question[];
}

const base = '/api/v1/quizzes';
export const loadPractice = (id: number, signal: AbortSignal) =>
  apiRequest<Practice>(base + '/' + id + '/practice', { signal });
export const submitPractice = (practice: Practice, answers: number[]) =>
  apiRequest<Attempt>(base + '/' + practice.quiz.id + '/attempts', {
    method: 'POST', body: { submissionId: practice.submissionId, answers },
  });
export const loadHistory = (signal: AbortSignal) => apiRequest<Attempt[]>(base + '/attempts', { signal });
export const loadResult = (id: number, signal: AbortSignal) =>
  apiRequest<Result>(base + '/attempts/' + id, { signal });
