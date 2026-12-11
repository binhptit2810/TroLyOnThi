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
  createdAt: string;
  updatedAt: string;
}

export interface CourseDetail {
  id: number;
  name: string;
  chapters: Chapter[];
  createdAt: string;
  updatedAt: string;
}
