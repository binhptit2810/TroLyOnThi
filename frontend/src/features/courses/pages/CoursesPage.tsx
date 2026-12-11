import { ArrowRight, BookOpen, Check, Pencil, Plus, RefreshCw, X } from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import { createCourse, listCourses, renameCourse } from '../api/coursesApi';
import type { CourseSummary } from '../types';

export function CoursesPage() {
  const [courses, setCourses] = useState<CourseSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  // Create form state
  const [newCourseName, setNewCourseName] = useState('');
  const [createError, setCreateError] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);

  // Inline rename state
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editingName, setEditingName] = useState('');
  const [renameError, setRenameError] = useState<string | null>(null);
  const [renaming, setRenaming] = useState(false);

  const loadData = useCallback(async (signal?: AbortSignal) => {
    setLoading(true);
    setLoadError(null);
    try {
      const items = await listCourses(signal);
      setCourses(items);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') {
        return;
      }
      setLoadError(
        err instanceof ApiError
          ? err.message
          : 'Không thể tải danh sách môn học. Vui lòng thử lại.',
      );
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadData(controller.signal);
    return () => controller.abort();
  }, [loadData]);

  async function handleCreateCourse(event: FormEvent) {
    event.preventDefault();
    setCreateError(null);

    const trimmed = newCourseName.trim();
    if (trimmed.length < 2) {
      setCreateError('Tên môn học phải có ít nhất 2 ký tự.');
      return;
    }

    setCreating(true);
    try {
      const created = await createCourse(trimmed);
      setCourses((prev) => [created, ...prev]);
      setNewCourseName('');
    } catch (err) {
      if (err instanceof ApiError) {
        setCreateError(err.fieldErrors.name ?? err.message);
      } else {
        setCreateError('Không thể tạo môn học mới. Vui lòng thử lại.');
      }
    } finally {
      setCreating(false);
    }
  }

  function startEditing(course: CourseSummary) {
    setEditingId(course.id);
    setEditingName(course.name);
    setRenameError(null);
  }

  function cancelEditing() {
    setEditingId(null);
    setEditingName('');
    setRenameError(null);
  }

  async function handleRenameSubmit(event: FormEvent, courseId: number) {
    event.preventDefault();
    setRenameError(null);

    const trimmed = editingName.trim();
    if (trimmed.length < 2) {
      setRenameError('Tên môn học phải có ít nhất 2 ký tự.');
      return;
    }

    setRenaming(true);
    try {
      const updated = await renameCourse(courseId, trimmed);
      setCourses((prev) => prev.map((c) => (c.id === courseId ? updated : c)));
      cancelEditing();
    } catch (err) {
      if (err instanceof ApiError) {
        setRenameError(err.fieldErrors.name ?? err.message);
      } else {
        setRenameError('Không thể đổi tên môn học. Vui lòng thử lại.');
      }
    } finally {
      setRenaming(false);
    }
  }

  return (
    <div className="section-stack">
      <div className="page-header">
        <div>
          <h1 className="page-title">Môn học của tôi</h1>
          <p className="page-subtitle">
            Tạo và sắp xếp các môn học cá nhân, sau đó chia chương để chuẩn bị ôn thi.
          </p>
        </div>
        {!loading && !loadError ? (
          <span className="badge badge-blue">{courses.length} môn học</span>
        ) : null}
      </div>

      <section className="card" aria-labelledby="create-course-heading">
        <h2
          id="create-course-heading"
          style={{ margin: '0 0 12px', fontSize: 16, fontWeight: 700 }}
        >
          Tạo môn học mới
        </h2>

        <form className="form-stack" onSubmit={handleCreateCourse} noValidate>
          <div className="form-row">
            <div className="form-field">
              <label className="form-label" htmlFor="new-course-name">
                Tên môn học
              </label>
              <input
                id="new-course-name"
                type="text"
                className={`form-input${createError ? ' has-error' : ''}`}
                placeholder="Ví dụ: Cấu trúc dữ liệu và Giải thuật"
                value={newCourseName}
                onChange={(e) => {
                  setNewCourseName(e.target.value);
                  if (createError) setCreateError(null);
                }}
                disabled={creating}
              />
            </div>

            <div style={{ paddingTop: 26 }}>
              <button type="submit" className="btn btn-primary" disabled={creating}>
                {creating ? (
                  <>
                    <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                    <span>Đang tạo...</span>
                  </>
                ) : (
                  <>
                    <Plus size={16} />
                    <span>Tạo môn học</span>
                  </>
                )}
              </button>
            </div>
          </div>

          {createError ? <ErrorAlert message={createError} /> : null}
        </form>
      </section>

      {loading ? (
        <LoadingState label="Đang tải danh sách môn học..." />
      ) : loadError ? (
        <ErrorAlert
          message={loadError}
          action={
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => void loadData()}
            >
              <RefreshCw size={14} />
              <span>Thử lại</span>
            </button>
          }
        />
      ) : courses.length === 0 ? (
        <EmptyState
          icon={<BookOpen size={24} />}
          title="Chưa có môn học nào"
          description="Hãy nhập tên môn học đầu tiên ở khung phía trên để bắt đầu tổ chức các chương ôn thi của bạn."
          action={
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => document.getElementById('new-course-name')?.focus()}
            >
              <Plus size={16} />
              <span>Tạo môn học đầu tiên</span>
            </button>
          }
        />
      ) : (
        <div className="course-grid">
          {courses.map((course) => {
            const isEditing = editingId === course.id;
            return (
              <article key={course.id} className="course-card">
                <div className="course-card-top">
                  <span className="course-icon-box" aria-hidden="true">
                    <BookOpen size={19} />
                  </span>
                  <span className="badge badge-neutral">{course.chapterCount} chương</span>
                </div>

                {isEditing ? (
                  <form
                    className="form-stack"
                    style={{ gap: 10 }}
                    onSubmit={(e) => handleRenameSubmit(e, course.id)}
                    noValidate
                  >
                    <input
                      type="text"
                      aria-label="Tên môn học mới"
                      className={`form-input${renameError ? ' has-error' : ''}`}
                      value={editingName}
                      onChange={(e) => {
                        setEditingName(e.target.value);
                        if (renameError) setRenameError(null);
                      }}
                      disabled={renaming}
                      autoFocus
                    />
                    {renameError ? <span className="field-error">{renameError}</span> : null}
                    <div style={{ display: 'flex', gap: 8 }}>
                      <button
                        type="submit"
                        className="btn btn-primary btn-sm"
                        disabled={renaming}
                      >
                        {renaming ? (
                          <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                        ) : (
                          <Check size={14} />
                        )}
                        <span>Lưu</span>
                      </button>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        onClick={cancelEditing}
                        disabled={renaming}
                      >
                        <X size={14} />
                        <span>Hủy</span>
                      </button>
                    </div>
                  </form>
                ) : (
                  <div>
                    <h3 className="course-title">{course.name}</h3>
                    <div className="course-meta">Mã môn #{course.id}</div>
                  </div>
                )}

                {!isEditing ? (
                  <div className="course-actions">
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      onClick={() => startEditing(course)}
                    >
                      <Pencil size={14} />
                      <span>Đổi tên</span>
                    </button>

                    <Link to={`/courses/${course.id}`} className="btn btn-primary btn-sm">
                      <span>Mở môn học</span>
                      <ArrowRight size={14} />
                    </Link>
                  </div>
                ) : null}
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
}
