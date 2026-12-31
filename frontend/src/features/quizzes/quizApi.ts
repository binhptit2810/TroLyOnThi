import { apiRequest } from '../../shared/api/httpClient';

export interface Model {
  id: string;
  label: string;
  available: boolean;
  maxChars: number;
}

export interface Question {
  prompt: string;
  options: string[];
  correctIndex: number;
  explanation: string;
  quote: string;
}

export interface QuizSummary {
  id: number;
  courseId: number | null;
  bankCohortId?: number | null;
  community: boolean;
  title: string;
  sourceName: string;
  createdAt: string;
  count: number;
}

interface Selection {
  courseId: number;
  chapterId: number;
}

const base = '/api/v1/quizzes';
export const savePersonal = (id: number | undefined, title: string, courseId: number | null, questions: Question[]) =>
  apiRequest<QuizSummary>(id ? base + '/' + id : base + '/manual', {
    method: id ? 'PUT' : 'POST', body: { title, courseId, draft: { questions } },
  });
export const deletePersonal = (id: number) => apiRequest<void>(base + '/' + id, { method: 'DELETE' });
export const listModels = (signal: AbortSignal) => apiRequest<Model[]>(base + '/models', { signal });
export const listQuizzes = (signal: AbortSignal) => apiRequest<QuizSummary[]>(base, { signal });
export const getQuiz = (id: number, signal?: AbortSignal) =>
  apiRequest<{ quiz: QuizSummary; questions: Question[] }>(base + '/' + id, { signal });
export const getSource = ({ courseId, chapterId }: Selection, signal: AbortSignal) =>
  apiRequest<{ text: string }>(base + '/source?courseId=' + courseId + '&chapterId=' + chapterId, { signal });
export const generate = (body: Selection & { source: string; consentVersion?: string; count: number; model: string }) =>
  apiRequest<{ questions: Question[] }>(base + '/generate', { method: 'POST', body });
export const saveQuiz = (selection: Selection, title: string, questions: Question[]) =>
  apiRequest<QuizSummary>(base, { method: 'POST', body: { ...selection, title, draft: { questions } } });
