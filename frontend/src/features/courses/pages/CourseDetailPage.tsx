import {
  ArrowLeft,
  Check,
  Layers,
  Pencil,
  Plus,
  RefreshCw,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import {
  createChapter,
  getCourseDetail,
  renameChapter,
  renameCourse,
} from '../api/coursesApi';
import type { Chapter, CourseDetail } from '../types';

export function CourseDetailPage() {
  const { courseId: rawCourseId } = useParams();
  const courseId = Number(rawCourseId);
  const isValidId = Number.isInteger(courseId) && courseId > 0;

  const [course, setCourse] = useState<CourseDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  // Rename course state
  const [editingCourse, setEditingCourse] = useState(false);
  const [courseNameDraft, setCourseNameDraft] = useState('');
  const [courseRenameError, setCourseRenameError] = useState<string | null>(null);
  const [savingCourseName, setSavingCourseName] = useState(false);

  // Add chapter state
  const [chapterName, setChapterName] = useState('');
  const [chapterPosition, setChapterPosition] = useState('');
  const [createChapterError, setCreateChapterError] = useState<string | null>(null);
  const [creatingChapter, setCreatingChapter] = useState(false);

  // Rename chapter state
  const [editingChapterId, setEditingChapterId] = useState<number | null>(null);
  const [chapterNameDraft, setChapterNameDraft] = useState('');
  const [chapterRenameError, setChapterRenameError] = useState<string | null>(null);
  const [savingChapterName, setSavingChapterName] = useState(false);

  const loadCourse = useCallback(
    async (signal?: AbortSignal) => {
      if (!isValidId) {
        setLoadError('Mã môn học không hợp lệ.');
        setLoading(false);
        return;
      }
      setLoading(true);
      setLoadError(null);
      try {
        const detail = await getCourseDetail(courseId, signal);
        setCourse(detail);
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') {
          return;
        }
        setLoadError(
          err instanceof ApiError
            ? err.message
            : 'Không thể tải thông tin môn học. Vui lòng thử lại.',
        );
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [courseId, isValidId],
  );

  useEffect(() => {
    const controller = new AbortController();
    void loadCourse(controller.signal);
    return () => controller.abort();
  }, [loadCourse]);

  function startRenameCourse() {
    if (!course) return;
    setCourseNameDraft(course.name);
    setCourseRenameError(null);
    setEditingCourse(true);
  }

  async function handleRenameCourseSubmit(event: FormEvent) {
    event.preventDefault();
    if (!course) return;
    setCourseRenameError(null);

    const trimmed = courseNameDraft.trim();
    if (trimmed.length < 2) {
      setCourseRenameError('Tên môn học phải có ít nhất 2 ký tự.');
      return;
    }

    setSavingCourseName(true);
    try {
      const updated = await renameCourse(course.id, trimmed);
      setCourse((prev) =>
        prev ? { ...prev, name: updated.name, updatedAt: updated.updatedAt } : prev,
      );
      setEditingCourse(false);
    } catch (err) {
      if (err instanceof ApiError) {
        setCourseRenameError(err.fieldErrors.name ?? err.message);
      } else {
        setCourseRenameError('Không thể cập nhật tên môn học.');
      }
    } finally {
      setSavingCourseName(false);
    }
  }

  async function handleAddChapter(event: FormEvent) {
    event.preventDefault();
    if (!course) return;
    setCreateChapterError(null);

    const trimmed = chapterName.trim();
    if (trimmed.length < 2) {
      setCreateChapterError('Tên chương phải có ít nhất 2 ký tự.');
      return;
    }

    let parsedPosition: number | undefined;
    if (chapterPosition.trim() !== '') {
      const num = Number(chapterPosition.trim());
      if (!Number.isInteger(num) || num < 1) {
        setCreateChapterError('Vị trí chương phải là số nguyên lớn hơn hoặc bằng 1.');
        return;
      }
      parsedPosition = num;
    }

    setCreatingChapter(true);
    try {
      const created = await createChapter(course.id, {
        name: trimmed,
        ...(parsedPosition !== undefined ? { position: parsedPosition } : {}),
      });
      setCourse((prev) => {
        if (!prev) return prev;
        const nextChapters = [...prev.chapters, created].sort(
          (a, b) => a.position - b.position || a.id - b.id,
        );
        return { ...prev, chapters: nextChapters };
      });
      setChapterName('');
      setChapterPosition('');
    } catch (err) {
      if (err instanceof ApiError) {
        setCreateChapterError(
          err.fieldErrors.name ?? err.fieldErrors.position ?? err.message,
        );
      } else {
        setCreateChapterError('Không thể thêm chương mới. Vui lòng thử lại.');
      }
    } finally {
      setCreatingChapter(false);
    }
  }

  function startRenameChapter(chapter: Chapter) {
    setEditingChapterId(chapter.id);
    setChapterNameDraft(chapter.name);
    setChapterRenameError(null);
  }

  function cancelRenameChapter() {
    setEditingChapterId(null);
    setChapterNameDraft('');
    setChapterRenameError(null);
  }

  async function handleRenameChapterSubmit(event: FormEvent, chapterId: number) {
    event.preventDefault();
    if (!course) return;
    setChapterRenameError(null);

    const trimmed = chapterNameDraft.trim();
    if (trimmed.length < 2) {
      setChapterRenameError('Tên chương phải có ít nhất 2 ký tự.');
      return;
    }

    setSavingChapterName(true);
    try {
      const updated = await renameChapter(course.id, chapterId, trimmed);
      setCourse((prev) => {
        if (!prev) return prev;
        return {
          ...prev,
          chapters: prev.chapters.map((ch) => (ch.id === chapterId ? updated : ch)),
        };
      });
      cancelRenameChapter();
    } catch (err) {
      if (err instanceof ApiError) {
        setChapterRenameError(err.fieldErrors.name ?? err.message);
      } else {
        setChapterRenameError('Không thể đổi tên chương. Vui lòng thử lại.');
      }
    } finally {
      setSavingChapterName(false);
    }
  }

  return (
    <div className="section-stack">
      <div>
        <Link to="/courses" className="back-link">
          <ArrowLeft size={16} />
          <span>Quay lại danh sách môn học</span>
        </Link>
      </div>

      {loading ? (
        <LoadingState label="Đang tải chi tiết môn học và danh sách chương..." />
      ) : loadError || !course ? (
        <ErrorAlert
          message={loadError ?? 'Không tìm thấy môn học.'}
          action={
            <div style={{ display: 'flex', gap: 8 }}>
              {isValidId ? (
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => void loadCourse()}
                >
                  <RefreshCw size={14} />
                  <span>Thử lại</span>
                </button>
              ) : null}
              <Link to="/courses" className="btn btn-primary btn-sm">
                Danh sách môn
              </Link>
            </div>
          }
        />
      ) : (
        <>
          <section className="card">
            {editingCourse ? (
              <form
                className="form-stack"
                style={{ gap: 10 }}
                onSubmit={handleRenameCourseSubmit}
                noValidate
              >
                <label className="form-label" htmlFor="edit-course-name">
                  Đổi tên môn học
                </label>
                <div className="inline-edit-form">
                  <input
                    id="edit-course-name"
                    type="text"
                    className={`form-input${courseRenameError ? ' has-error' : ''}`}
                    value={courseNameDraft}
                    onChange={(e) => {
                      setCourseNameDraft(e.target.value);
                      if (courseRenameError) setCourseRenameError(null);
                    }}
                    disabled={savingCourseName}
                    autoFocus
                  />
                  <button
                    type="submit"
                    className="btn btn-primary btn-sm"
                    disabled={savingCourseName}
                  >
                    {savingCourseName ? (
                      <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                    ) : (
                      <Check size={14} />
                    )}
                    <span>Lưu tên môn</span>
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => setEditingCourse(false)}
                    disabled={savingCourseName}
                  >
                    <X size={14} />
                    <span>Hủy</span>
                  </button>
                </div>
                {courseRenameError ? <ErrorAlert message={courseRenameError} /> : null}
              </form>
            ) : (
              <div
                style={{
                  display: 'flex',
                  flexWrap: 'wrap',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  gap: 14,
                }}
              >
                <div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
                    <h1 className="page-title">{course.name}</h1>
                    <span className="badge badge-blue">{course.chapters.length} chương</span>
                  </div>
                  <p className="page-subtitle">
                    Quản lý các chương kiến thức theo thứ tự để sẵn sàng tạo bộ câu hỏi ôn thi.
                  </p>
                </div>

                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={startRenameCourse}
                >
                  <Pencil size={14} />
                  <span>Đổi tên môn</span>
                </button>
              </div>
            )}
          </section>

          <section className="card" aria-labelledby="add-chapter-heading">
            <h2
              id="add-chapter-heading"
              style={{ margin: '0 0 12px', fontSize: 16, fontWeight: 700 }}
            >
              Thêm chương mới
            </h2>

            <form className="form-stack" onSubmit={handleAddChapter} noValidate>
              <div className="form-row">
                <div className="form-field" style={{ flex: 3, minWidth: 220 }}>
                  <label className="form-label" htmlFor="new-chapter-name">
                    Tên chương
                  </label>
                  <input
                    id="new-chapter-name"
                    type="text"
                    className={`form-input${createChapterError ? ' has-error' : ''}`}
                    placeholder="Ví dụ: Độ phức tạp thuật toán và đệ quy"
                    value={chapterName}
                    onChange={(e) => {
                      setChapterName(e.target.value);
                      if (createChapterError) setCreateChapterError(null);
                    }}
                    disabled={creatingChapter}
                  />
                </div>

                <div className="form-field" style={{ flex: 1, minWidth: 140 }}>
                  <label className="form-label" htmlFor="new-chapter-position">
                    Thứ tự (tùy chọn)
                  </label>
                  <input
                    id="new-chapter-position"
                    type="number"
                    min={1}
                    step={1}
                    className="form-input"
                    placeholder="Tự động nối tiếp"
                    value={chapterPosition}
                    onChange={(e) => {
                      setChapterPosition(e.target.value);
                      if (createChapterError) setCreateChapterError(null);
                    }}
                    disabled={creatingChapter}
                  />
                </div>

                <div style={{ paddingTop: 26 }}>
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={creatingChapter}
                  >
                    {creatingChapter ? (
                      <>
                        <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                        <span>Đang thêm...</span>
                      </>
                    ) : (
                      <>
                        <Plus size={16} />
                        <span>Thêm chương</span>
                      </>
                    )}
                  </button>
                </div>
              </div>

              {createChapterError ? <ErrorAlert message={createChapterError} /> : null}
            </form>
          </section>

          <section className="section-stack" aria-labelledby="chapter-list-heading">
            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
              }}
            >
              <h2
                id="chapter-list-heading"
                style={{ margin: 0, fontSize: 17, fontWeight: 700 }}
              >
                Danh sách chương
              </h2>
              <span className="course-meta">Sắp xếp theo thứ tự chương</span>
            </div>

            {course.chapters.length === 0 ? (
              <EmptyState
                icon={<Layers size={24} />}
                title="Môn học này chưa có chương nào"
                description="Hãy thêm chương đầu tiên ở khung phía trên để chia nhỏ nội dung ôn tập theo từng phần."
                action={
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={() => document.getElementById('new-chapter-name')?.focus()}
                  >
                    <Plus size={16} />
                    <span>Thêm chương đầu tiên</span>
                  </button>
                }
              />
            ) : (
              <div className="chapter-list">
                {course.chapters.map((chapter) => {
                  const isEditing = editingChapterId === chapter.id;
                  return (
                    <div key={chapter.id} className="chapter-row">
                      {isEditing ? (
                        <form
                          className="form-stack"
                          style={{ gap: 8 }}
                          onSubmit={(e) => handleRenameChapterSubmit(e, chapter.id)}
                          noValidate
                        >
                          <div className="inline-edit-form">
                            <span className="chapter-pos" style={{ alignSelf: 'center' }}>
                              Chương {chapter.position}
                            </span>
                            <input
                              type="text"
                              aria-label={`Đổi tên chương ${chapter.position}`}
                              className={`form-input${chapterRenameError ? ' has-error' : ''}`}
                              value={chapterNameDraft}
                              onChange={(e) => {
                                setChapterNameDraft(e.target.value);
                                if (chapterRenameError) setChapterRenameError(null);
                              }}
                              disabled={savingChapterName}
                              autoFocus
                            />
                            <button
                              type="submit"
                              className="btn btn-primary btn-sm"
                              disabled={savingChapterName}
                            >
                              {savingChapterName ? (
                                <span
                                  className="spinner spinner-sm spinner-light"
                                  aria-hidden="true"
                                />
                              ) : (
                                <Check size={14} />
                              )}
                              <span>Lưu</span>
                            </button>
                            <button
                              type="button"
                              className="btn btn-secondary btn-sm"
                              onClick={cancelRenameChapter}
                              disabled={savingChapterName}
                            >
                              <X size={14} />
                              <span>Hủy</span>
                            </button>
                          </div>
                          {chapterRenameError ? (
                            <span className="field-error">{chapterRenameError}</span>
                          ) : null}
                        </form>
                      ) : (
                        <div className="chapter-row-main">
                          <div className="chapter-info">
                            <span className="chapter-pos">Chương {chapter.position}</span>
                            <span className="chapter-name">{chapter.name}</span>
                          </div>
                          <button
                            type="button"
                            className="btn btn-ghost btn-sm"
                            onClick={() => startRenameChapter(chapter)}
                          >
                            <Pencil size={14} />
                            <span>Đổi tên</span>
                          </button>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
