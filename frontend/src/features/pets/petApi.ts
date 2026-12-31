import { apiRequest } from '../../shared/api/httpClient';

export const species = { bird: 'Chim xanh', cat: 'Mèo', dog: 'Cún con', rabbit: 'Thỏ', bear: 'Gấu' };
export const coats = { blue: 'Xanh dương', mint: 'Xanh ngọc', orange: 'Cam', purple: 'Tím', pink: 'Hồng' };
export const colors = { blue: '#2870ff', mint: '#54d6b0', orange: '#ffab62', purple: '#c1abff', pink: '#ffb8c7' };
export const accessories = { glasses: 'Kính tròn', bow: 'Nơ', hat: 'Mũ len', none: 'Không' };
export const edges = { left: 'Trái', top: 'Trên', right: 'Phải', bottom: 'Dưới' };
export type Edge = keyof typeof edges;
export type Species = keyof typeof species;
export interface Pet {
  name: string;
  species: Species;
  coat: keyof typeof coats;
  accessory: keyof typeof accessories;
  visible: boolean;
  edge: Edge;
  percent: number;
}

export const initialPet: Pet = {
  name: 'Bắp', species: 'bird', coat: 'blue', accessory: 'glasses', visible: true, edge: 'right', percent: 74,
};
export interface Profile { onboarding: boolean; pet: Pet | null }
export interface StudyCourse { id: number; name: string }
interface StudyLink { courseId: number; chapterId: number | null; title: string; detail: string }
interface Reply { answer: string; links?: StudyLink[]; studyCourse?: StudyCourse | null }
export interface Turn extends Reply { question: string }
const base = '/api/v1/pet';
export const getProfile = (signal: AbortSignal) => apiRequest<Profile>(base, { signal });
export const savePet = (pet: Pet) => apiRequest<Profile>(base, { method: 'PUT', body: pet });
export const skipPet = () => apiRequest<Profile>(base + '/skip', { method: 'POST' });
export const ask = (model: string, question: string, history: Turn[], signal: AbortSignal,
  source?: { courseId: number; chapterId: number } | { studyCourseId: number }, consentVersion?: string) =>
  apiRequest<Reply>(base + '/chat', {
    method: 'POST', signal, body: {
      model, question, consentVersion, history: history.slice(-3).map(({ question, answer }) => ({ question, answer })), ...source,
    },
  });
