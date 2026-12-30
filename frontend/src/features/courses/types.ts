export interface CourseSummary {
  id: number;
  name: string;
  sessionCount: number;
  chapterCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface CourseSession {
  id: number;
  name: string;
}

export interface Chapter {
  sessionId: number;
  id: number;
  courseId: number;
  name: string;
  position: number;
  hasLecture: boolean;
  lectureCharCount: number;
  lectureUpdatedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface TrashItem {
  kind: 'COURSE' | 'SESSION' | 'CHAPTER';
  id: number;
  courseId: number;
  name: string;
  parent: string;
  expiresAt: string;
  blocked: boolean;
}

export interface ChapterLecture {
  version: number;
  autoSaved: boolean;
  sessionId: number;
  sessionName: string;
  id: number;
  courseId: number;
  courseName: string;
  name: string;
  position: number;
  lectureContent: string;
  hasLecture: boolean;
  charCount: number;
  wordCount: number;
  lectureUpdatedAt: string | null;
  updatedAt: string;
}

export interface LectureImageAsset {
  id: number;
  url: string;
  contentType: string;
  sizeBytes: number;
}

export interface LectureDocumentExtraction {
  fileName: string;
  fileType: 'PDF' | 'DOCX' | 'TXT';
  sizeBytes: number;
  pageCount: number | null;
  extractedText: string;
  extractedHtml: string;
  charCount: number;
  wordCount: number;
  possiblyScanned: boolean;
  warning: string | null;
}

export interface CourseDetail {
  id: number;
  name: string;
  sessions: CourseSession[];
  chapters: Chapter[];
  createdAt: string;
  updatedAt: string;
}
