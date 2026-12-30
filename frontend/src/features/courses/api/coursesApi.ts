import { apiRequest } from '../../../shared/api/httpClient';
import type {
  Chapter,
  ChapterLecture,
  TrashItem,
  CourseDetail,
  CourseSession,
  CourseSummary,
  LectureDocumentExtraction,
  LectureImageAsset,
} from '../types';

export function listCourses(signal?: AbortSignal): Promise<CourseSummary[]> {
  return apiRequest<CourseSummary[]>('/api/v1/courses', { signal });
}

export function createCourse(name: string): Promise<CourseSummary> {
  return apiRequest<CourseSummary>('/api/v1/courses', {
    method: 'POST',
    body: { name },
  });
}

export function getCourseDetail(courseId: number, signal?: AbortSignal): Promise<CourseDetail> {
  return apiRequest<CourseDetail>(`/api/v1/courses/${courseId}`, { signal });
}

export function renameCourse(courseId: number, name: string): Promise<CourseSummary> {
  return apiRequest<CourseSummary>(`/api/v1/courses/${courseId}`, {
    method: 'PATCH',
    body: { name },
  });
}

export function deleteCourse(courseId: number): Promise<void> {
  return apiRequest<void>(`/api/v1/courses/${courseId}`, {
    method: 'DELETE',
  });
}

export function createSession(courseId: number, name: string) {
  return apiRequest<CourseSession>(`/api/v1/courses/${courseId}/sessions`, {
    method: 'POST', body: { name },
  });
}

export function renameSession(courseId: number, id: number, name: string) {
  return apiRequest<CourseSession>(`/api/v1/courses/${courseId}/sessions/${id}`, {
    method: 'PATCH', body: { name },
  });
}

export function deleteSession(courseId: number, id: number) {
  return apiRequest<void>(`/api/v1/courses/${courseId}/sessions/${id}`, { method: 'DELETE' });
}

export function createChapter(
  courseId: number,
  payload: { name: string; sessionId: number; position?: number },
): Promise<Chapter> {
  return apiRequest<Chapter>(`/api/v1/courses/${courseId}/chapters`, {
    method: 'POST',
    body: payload,
  });
}

export function renameChapter(
  courseId: number,
  chapterId: number,
  name: string,
  sessionId: number,
): Promise<Chapter> {
  return apiRequest<Chapter>(`/api/v1/courses/${courseId}/chapters/${chapterId}`, {
    method: 'PATCH',
    body: { name, sessionId },
  });
}

export function deleteChapter(courseId: number, chapterId: number): Promise<void> {
  return apiRequest<void>(`/api/v1/courses/${courseId}/chapters/${chapterId}`, {
    method: 'DELETE',
  });
}

export function getChapterLecture(
  courseId: number,
  chapterId: number,
  signal?: AbortSignal,
): Promise<ChapterLecture> {
  return apiRequest<ChapterLecture>(`/api/v1/courses/${courseId}/chapters/${chapterId}/lecture`, {
    signal,
  });
}

export function updateChapterLecture(
  courseId: number,
  chapterId: number,
  lectureContent: string,
  version: number,
  autoSave: boolean,
): Promise<ChapterLecture> {
  return apiRequest<ChapterLecture>(`/api/v1/courses/${courseId}/chapters/${chapterId}/lecture`, {
    method: 'PUT',
    body: { lectureContent, version, autoSave },
  });
}

export function uploadLectureImage(
  courseId: number,
  chapterId: number,
  file: File,
): Promise<LectureImageAsset> {
  const formData = new FormData();
  formData.append('file', file);
  return apiRequest<LectureImageAsset>(
    `/api/v1/courses/${courseId}/chapters/${chapterId}/lecture/images`,
    {
      method: 'POST',
      body: formData,
    },
  );
}

export function importLectureImageFromUrl(
  courseId: number,
  chapterId: number,
  url: string,
): Promise<LectureImageAsset> {
  return apiRequest<LectureImageAsset>(
    `/api/v1/courses/${courseId}/chapters/${chapterId}/lecture/images/from-url`,
    {
      method: 'POST',
      body: { url },
    },
  );
}

export function extractLectureDocument(
  courseId: number,
  chapterId: number,
  file: File,
): Promise<LectureDocumentExtraction> {
  const formData = new FormData();
  formData.append('file', file);
  return apiRequest<LectureDocumentExtraction>(
    `/api/v1/courses/${courseId}/chapters/${chapterId}/lecture/extract-document`,
    {
      method: 'POST',
      body: formData,
    },
  );
}
export const listTrash = (signal: AbortSignal) =>
  apiRequest<TrashItem[]>('/api/v1/courses/trash', { signal });

export const restoreItem = ({ kind, id }: TrashItem) =>
  apiRequest<void>(`/api/v1/courses/trash/${kind}/${id}/restore`, { method: 'POST' });
