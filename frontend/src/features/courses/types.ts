export interface CourseSummary {
  id: number;
  name: string;
  chapterCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface Chapter {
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

export interface ChapterLecture {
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
  chapters: Chapter[];
  createdAt: string;
  updatedAt: string;
}
