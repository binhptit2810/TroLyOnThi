import { apiRequest } from '../../shared/api/httpClient';
import type { Question, QuizSummary } from './quizApi';

export type QuestionState = 'AVAILABLE' | 'REPORTED' | 'WITHDRAWN';

export interface Practice {
  quiz: QuizSummary;
  submissionId: string;
  draft: { currentIndex: number; answers: number[] } | null;
  questions: Pick<Question, 'prompt' | 'options'>[];
  questionStates: QuestionState[];
}

export interface Attempt {
  id: number;
  quiz: QuizSummary;
  submittedAt: string;
  correctCount: number;
  score: number;
  canRetry: boolean;
}

export interface Result {
  attempt: Attempt;
  answers: number[];
  questions: Question[];
  questionStates: QuestionState[];
}

const base = '/api/v1/quizzes';
export const loadPractice = (id: number, signal: AbortSignal) =>
  apiRequest<Practice>(base + '/' + id + '/practice', { signal });
export const savePractice = (practice: Practice, currentIndex: number, answers: number[]) =>
  apiRequest<void>(base + '/' + practice.quiz.id + '/practice', {
    method: 'PUT', body: { submissionId: practice.submissionId, currentIndex, answers },
  });
export const submitPractice = (practice: Practice, answers: number[]) =>
  apiRequest<Attempt>(base + '/' + practice.quiz.id + '/attempts', {
    method: 'POST', body: { submissionId: practice.submissionId, answers },
  });
export const loadHistory = (signal: AbortSignal) => apiRequest<Attempt[]>(base + '/attempts', { signal });
export const loadResult = (id: number, signal: AbortSignal) =>
  apiRequest<Result>(base + '/attempts/' + id, { signal });
