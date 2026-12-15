import { apiRequest } from '../../../shared/api/httpClient';
import type { Chapter, CourseDetail, CourseSummary } from '../types';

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

export function createChapter(
  courseId: number,
  payload: { name: string; position?: number },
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
): Promise<Chapter> {
  return apiRequest<Chapter>(`/api/v1/courses/${courseId}/chapters/${chapterId}`, {
    method: 'PATCH',
    body: { name },
  });
}

export function deleteChapter(courseId: number, chapterId: number): Promise<void> {
  return apiRequest<void>(`/api/v1/courses/${courseId}/chapters/${chapterId}`, {
    method: 'DELETE',
  });
}
