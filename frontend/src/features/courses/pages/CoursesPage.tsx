import { useToast } from '../../../shared/components/ToastProvider';
import {
  BookOpen,
  Check,
  FileText,
  Layers,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  Trash2,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import {
  createChapter,
  createCourse,
  deleteChapter,
  deleteCourse,
  getCourseDetail,
  listCourses,
  renameChapter,
  renameCourse,
} from '../api/coursesApi';
import type { Chapter, CourseDetail, CourseSummary } from '../types';

export function CoursesPage() {
  const notify = useToast();
  const { courseId: rawCourseId } = useParams();
  const navigate = useNavigate();

  const routeCourseId = useMemo(() => {
    if (!rawCourseId) return null;
    const parsed = Number(rawCourseId);
    return Number.isInteger(parsed) && parsed > 0 ? parsed : -1;
  }, [rawCourseId]);

  // Left column: course list
  const [courses, setCourses] = useState<CourseSummary[]>([]);
  const [loadingList, setLoadingList] = useState(true);
  const [listError, setListError] = useState<string | null>(null);
  const [searchQuery, setSearchQuery] = useState('');

  // Active selected course detail (right column)
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [courseDetail, setCourseDetail] = useState<CourseDetail | null>(null);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [detailError, setDetailError] = useState<string | null>(null);

  // Create course modal
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [newCourseName, setNewCourseName] = useState('');
  const [createCourseError, setCreateCourseError] = useState<string | null>(null);
  const [creatingCourse, setCreatingCourse] = useState(false);

  // Rename selected course inline
  const [editingCourse, setEditingCourse] = useState(false);
  const [courseNameDraft, setCourseNameDraft] = useState('');
  const [courseRenameError, setCourseRenameError] = useState<string | null>(null);
  const [savingCourseName, setSavingCourseName] = useState(false);

  // Add chapter inline panel
  const [showAddChapter, setShowAddChapter] = useState(false);
  const [chapterName, setChapterName] = useState('');
  const [chapterPosition, setChapterPosition] = useState('');
  const [createChapterError, setCreateChapterError] = useState<string | null>(null);
  const [creatingChapter, setCreatingChapter] = useState(false);

  // Rename chapter inline
  const [editingChapterId, setEditingChapterId] = useState<number | null>(null);
  const [chapterNameDraft, setChapterNameDraft] = useState('');
  const [chapterRenameError, setChapterRenameError] = useState<string | null>(null);
  const [savingChapterName, setSavingChapterName] = useState(false);

  // Delete confirmations
  const [confirmDeleteCourse, setConfirmDeleteCourse] = useState(false);
  const [deletingCourse, setDeletingCourse] = useState(false);
  const [confirmDeleteChapterId, setConfirmDeleteChapterId] = useState<number | null>(null);
  const [deletingChapterId, setDeletingChapterId] = useState<number | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadCourseList = useCallback(async (signal?: AbortSignal) => {
    setLoadingList(true);
    setListError(null);
    try {
      const items = await listCourses(signal);
      setCourses(items);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setListError(
        err instanceof ApiError
          ? err.message
          : 'Không thể tải danh sách môn học. Vui lòng thử lại.',
      );
    } finally {
      if (!signal?.aborted) {
        setLoadingList(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadCourseList(controller.signal);
    return () => controller.abort();
  }, [loadCourseList]);

  // Determine which course ID should be active
  useEffect(() => {
    if (routeCourseId !== null) {
      setSelectedId(routeCourseId);
      return;
    }
    if (!loadingList) {
      if (courses.length > 0) {
        setSelectedId((prev) =>
          prev && courses.some((c) => c.id === prev) ? prev : courses[0].id,
        );
      } else {
        setSelectedId(null);
      }
    }
  }, [routeCourseId, courses, loadingList]);

  // Load right-column detail whenever selectedId changes
  const loadCourseDetail = useCallback(async (id: number, signal?: AbortSignal) => {
    if (id <= 0) {
      setCourseDetail(null);
      setDetailError('Mã môn học không hợp lệ.');
      setLoadingDetail(false);
      return;
    }
    setLoadingDetail(true);
    setDetailError(null);
    setEditingCourse(false);
    setEditingChapterId(null);
    setShowAddChapter(false);
    setConfirmDeleteCourse(false);
    setConfirmDeleteChapterId(null);
    setActionError(null);
    try {
      const detail = await getCourseDetail(id, signal);
      setCourseDetail(detail);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setCourseDetail(null);
      setDetailError(
        err instanceof ApiError
          ? err.message
          : 'Không thể tải danh sách chương của môn học này.',
      );
    } finally {
      if (!signal?.aborted) {
        setLoadingDetail(false);
      }
    }
  }, []);

  useEffect(() => {
    if (selectedId === null) {
      setCourseDetail(null);
      setDetailError(null);
      return;
    }
    const controller = new AbortController();
    void loadCourseDetail(selectedId, controller.signal);
    return () => controller.abort();
  }, [selectedId, loadCourseDetail]);

  const normalizedQuery = searchQuery.trim().toLowerCase();

  const filteredCourses = useMemo(() => {
    if (!normalizedQuery) return courses;
    return courses.filter((course) => {
      if (course.name.toLowerCase().includes(normalizedQuery)) return true;
      if (courseDetail && courseDetail.id === course.id) {
        return courseDetail.chapters.some((ch) =>
          ch.name.toLowerCase().includes(normalizedQuery),
        );
      }
      return false;
    });
  }, [courses, courseDetail, normalizedQuery]);

  const filteredChapters = useMemo(() => {
    if (!courseDetail) return [];
    if (!normalizedQuery) return courseDetail.chapters;
    if (courseDetail.name.toLowerCase().includes(normalizedQuery)) {
      return courseDetail.chapters;
    }
    return courseDetail.chapters.filter((ch) =>
      ch.name.toLowerCase().includes(normalizedQuery),
    );
  }, [courseDetail, normalizedQuery]);

  function handleSelectCourse(courseId: number) {
    setSelectedId(courseId);
    navigate(`/courses/${courseId}`);
  }

  function openCreateModal() {
    setNewCourseName('');
    setCreateCourseError(null);
    setShowCreateModal(true);
  }

  async function handleCreateCourse(event: FormEvent) {
    event.preventDefault();
    setCreateCourseError(null);

    const trimmed = newCourseName.trim();
    if (trimmed.length < 2) {
      setCreateCourseError('Tên môn học phải có ít nhất 2 ký tự.');
      return;
    }

    setCreatingCourse(true);
    try {
      const created = await createCourse(trimmed);
      notify('Đã tạo môn học.');
      setCourses((prev) => [created, ...prev]);
      setShowCreateModal(false);
      setNewCourseName('');
      setSelectedId(created.id);
      navigate(`/courses/${created.id}`);
    } catch (err) {
      if (err instanceof ApiError) {
        setCreateCourseError(err.fieldErrors.name ?? err.message);
      } else {
        setCreateCourseError('Không thể tạo môn học mới. Vui lòng thử lại.');
      }
    } finally {
      setCreatingCourse(false);
    }
  }

  function startRenameCourse() {
    if (!courseDetail) return;
    setCourseNameDraft(courseDetail.name);
    setCourseRenameError(null);
    setEditingCourse(true);
  }

  async function handleRenameCourseSubmit(event: FormEvent) {
    event.preventDefault();
    if (!courseDetail) return;
    setCourseRenameError(null);

    const trimmed = courseNameDraft.trim();
    if (trimmed.length < 2) {
      setCourseRenameError('Tên môn học phải có ít nhất 2 ký tự.');
      return;
    }

    setSavingCourseName(true);
    try {
      const updated = await renameCourse(courseDetail.id, trimmed);
      notify('Đã đổi tên môn học.');
      setCourseDetail((prev) =>
        prev ? { ...prev, name: updated.name, updatedAt: updated.updatedAt } : prev,
      );
      setCourses((prev) => prev.map((c) => (c.id === updated.id ? updated : c)));
      setEditingCourse(false);
    } catch (err) {
      if (err instanceof ApiError) {
        setCourseRenameError(err.fieldErrors.name ?? err.message);
      } else {
        setCourseRenameError('Không thể đổi tên môn học. Vui lòng thử lại.');
      }
    } finally {
      setSavingCourseName(false);
    }
  }

  async function handleAddChapter(event: FormEvent) {
    event.preventDefault();
    if (!courseDetail) return;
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
        setCreateChapterError('Thứ tự chương phải là số nguyên lớn hơn hoặc bằng 1.');
        return;
      }
      parsedPosition = num;
    }

    setCreatingChapter(true);
    try {
      const created = await createChapter(courseDetail.id, {
        name: trimmed,
        ...(parsedPosition !== undefined ? { position: parsedPosition } : {}),
      });
      notify('Đã thêm chương.');
      setCourseDetail((prev) => {
        if (!prev) return prev;
        const nextChapters = [...prev.chapters, created].sort(
          (a, b) => a.position - b.position || a.id - b.id,
        );
        return { ...prev, chapters: nextChapters };
      });
      setCourses((prev) =>
        prev.map((c) =>
          c.id === courseDetail.id ? { ...c, chapterCount: c.chapterCount + 1 } : c,
        ),
      );
      setChapterName('');
      setChapterPosition('');
      setShowAddChapter(false);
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
    if (!courseDetail) return;
    setChapterRenameError(null);

    const trimmed = chapterNameDraft.trim();
    if (trimmed.length < 2) {
      setChapterRenameError('Tên chương phải có ít nhất 2 ký tự.');
      return;
    }

    setSavingChapterName(true);
    try {
      const updated = await renameChapter(courseDetail.id, chapterId, trimmed);
      notify('Đã đổi tên chương.');
      setCourseDetail((prev) => {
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

  async function handleConfirmDeleteCourse() {
    if (!courseDetail) return;
    setDeletingCourse(true);
    setActionError(null);
    try {
      await deleteCourse(courseDetail.id);
      notify('Đã xóa môn học.');
      const remaining = courses.filter((c) => c.id !== courseDetail.id);
      setCourses(remaining);
      setConfirmDeleteCourse(false);
      if (remaining.length > 0) {
        setSelectedId(remaining[0].id);
        navigate(`/courses/${remaining[0].id}`, { replace: true });
      } else {
        setSelectedId(null);
        setCourseDetail(null);
        navigate('/courses', { replace: true });
      }
    } catch (err) {
      setActionError(
        err instanceof ApiError
          ? err.message
          : 'Không thể xóa môn học này. Vui lòng thử lại.',
      );
    } finally {
      setDeletingCourse(false);
    }
  }

  async function handleConfirmDeleteChapter(chapterId: number) {
    if (!courseDetail) return;
    setDeletingChapterId(chapterId);
    setActionError(null);
    try {
      await deleteChapter(courseDetail.id, chapterId);
      notify('Đã xóa chương.');
      setCourseDetail((prev) =>
        prev
          ? { ...prev, chapters: prev.chapters.filter((ch) => ch.id !== chapterId) }
          : prev,
      );
      setCourses((prev) =>
        prev.map((c) =>
          c.id === courseDetail.id
            ? { ...c, chapterCount: Math.max(0, c.chapterCount - 1) }
            : c,
        ),
      );
      setConfirmDeleteChapterId(null);
    } catch (err) {
      setActionError(
        err instanceof ApiError
          ? err.message
          : 'Không thể xóa chương này. Vui lòng thử lại.',
      );
    } finally {
      setDeletingChapterId(null);
    }
  }

  return (
    <div className="section-stack">
      <div className="page-header banner-book tint-sun">
        <div>
          <h1 className="page-title">Môn học</h1>
          <p className="page-subtitle">
            Chọn một môn để quản lý chương và lưu, chỉnh sửa nội dung bài giảng.
          </p>
        </div>

        <button type="button" className="btn btn-primary" onClick={openCreateModal}>
          <Plus size={18} />
          <span>Thêm môn học</span>
        </button>
      </div>

      {loadingList ? (
        <LoadingState label="Đang tải danh sách môn học..." />
      ) : listError ? (
        <ErrorAlert
          message={listError}
          action={
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => void loadCourseList()}
            >
              <RefreshCw size={14} />
              <span>Thử lại</span>
            </button>
          }
        />
      ) : courses.length === 0 && routeCourseId === null ? (
        <EmptyState
          icon={<BookOpen size={24} />}
          title="Chưa có môn học nào"
          description="Bắt đầu bằng cách tạo môn học đầu tiên, sau đó thêm các chương học phần để tổ chức lộ trình ôn thi của bạn."
          action={
            <button type="button" className="btn btn-primary" onClick={openCreateModal}>
              <Plus size={17} />
              <span>Thêm môn học đầu tiên</span>
            </button>
          }
        />
      ) : (
        <div className="courses-grid-layout">
          {/* Left Column: Danh sách môn (Figma 1:354) */}
          <aside className="courses-sidebar-card" aria-label="Danh sách môn học">
            <div className="sidebar-header">
              <h2 className="sidebar-title">Danh sách môn</h2>
              <span className="sidebar-count">{courses.length} môn</span>
            </div>

            <div className="search-box">
              <Search size={16} className="search-box-icon" aria-hidden="true" />
              <input
                type="search"
                className="search-input"
                placeholder="Tìm môn học hoặc chương..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                aria-label="Tìm môn học hoặc chương"
              />
            </div>

            {filteredCourses.length === 0 ? (
              <div style={{ padding: '20px 8px', textAlign: 'center', color: '#64748b' }}>
                Không tìm thấy môn học phù hợp với &ldquo;{searchQuery}&rdquo;.
              </div>
            ) : (
              <div className="course-listbox" role="listbox" aria-label="Danh sách môn học">
                {filteredCourses.map((course) => {
                  const isSelected = selectedId === course.id;
                  return (
                    <button
                      key={course.id}
                      type="button"
                      role="option"
                      aria-selected={isSelected}
                      className={`course-option${isSelected ? ' selected' : ''}`}
                      onClick={() => handleSelectCourse(course.id)}
                    >
                      <span className="course-option-title">{course.name}</span>
                      <span className="course-option-meta">
                        {course.chapterCount} chương • Bộ câu hỏi sắp ra mắt
                      </span>
                    </button>
                  );
                })}
              </div>
            )}
          </aside>

          {/* Right Column: Chương học phần (Figma 1:385) */}
          <section className="chapters-panel-card" aria-label="Chương học phần">
            {loadingDetail ? (
              <LoadingState label="Đang tải chương học phần..." />
            ) : detailError ? (
              <ErrorAlert
                message={detailError}
                action={
                  selectedId && selectedId > 0 ? (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => void loadCourseDetail(selectedId)}
                    >
                      <RefreshCw size={14} />
                      <span>Thử lại</span>
                    </button>
                  ) : null
                }
              />
            ) : !courseDetail ? (
              <EmptyState
                icon={<Layers size={24} />}
                title="Chọn một môn học để xem chương"
                description="Chọn môn ở cột bên trái để xem, thêm mới hoặc đổi tên các chương học phần."
              />
            ) : (
              <>
                <div className="chapters-panel-head">
                  {editingCourse ? (
                    <form
                      className="form-stack"
                      style={{ width: '100%', gap: 10 }}
                      onSubmit={handleRenameCourseSubmit}
                      noValidate
                    >
                      <div className="panel-eyebrow">Đổi tên môn học</div>
                      <div className="inline-row">
                        <div className="form-field">
                          <input
                            type="text"
                            aria-label="Tên môn học mới"
                            className={`form-input form-input-sm${courseRenameError ? ' has-error' : ''}`}
                            value={courseNameDraft}
                            onChange={(e) => {
                              setCourseNameDraft(e.target.value);
                              if (courseRenameError) setCourseRenameError(null);
                            }}
                            disabled={savingCourseName}
                            autoFocus
                          />
                        </div>
                        <button
                          type="submit"
                          className="btn btn-primary btn-sm"
                          disabled={savingCourseName}
                        >
                          {savingCourseName ? (
                            <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                          ) : (
                            <Check size={15} />
                          )}
                          <span>Lưu</span>
                        </button>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => setEditingCourse(false)}
                          disabled={savingCourseName}
                        >
                          <X size={15} />
                          <span>Hủy</span>
                        </button>
                      </div>
                      {courseRenameError ? <ErrorAlert message={courseRenameError} /> : null}
                    </form>
                  ) : (
                    <>
                      <div>
                        <div className="panel-eyebrow">Chương học phần</div>
                        <h2 className="panel-course-title">{courseDetail.name}</h2>
                      </div>

                      <div className="panel-head-actions">
                        <span className="pill pill-neutral">
                          {courseDetail.chapters.length} chương
                        </span>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={startRenameCourse}
                        >
                          <Pencil size={14} />
                          <span>Đổi tên môn</span>
                        </button>
                        <button
                          type="button"
                          className="btn btn-danger-outline btn-sm"
                          onClick={() => {
                            setActionError(null);
                            setConfirmDeleteCourse((prev) => !prev);
                          }}
                        >
                          <Trash2 size={14} />
                          <span>Xóa môn</span>
                        </button>
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          onClick={() => {
                            setCreateChapterError(null);
                            setShowAddChapter((prev) => !prev);
                          }}
                        >
                          <Plus size={15} />
                          <span>Thêm chương</span>
                        </button>
                      </div>
                    </>
                  )}
                </div>

                {actionError ? <ErrorAlert message={actionError} /> : null}

                {confirmDeleteCourse ? (
                  <div className="confirm-inline-bar">
                    <span>
                      Xóa môn <strong>{courseDetail.name}</strong> cùng toàn bộ{' '}
                      {courseDetail.chapters.length} chương bên trong? Thao tác này không thể hoàn tác.
                    </span>
                    <div style={{ display: 'flex', gap: 8 }}>
                      <button
                        type="button"
                        className="btn btn-danger-outline btn-sm"
                        disabled={deletingCourse}
                        onClick={() => void handleConfirmDeleteCourse()}
                      >
                        {deletingCourse ? (
                          <span className="spinner spinner-sm" aria-hidden="true" />
                        ) : (
                          <Trash2 size={14} />
                        )}
                        <span>Xác nhận xóa</span>
                      </button>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        disabled={deletingCourse}
                        onClick={() => setConfirmDeleteCourse(false)}
                      >
                        Hủy
                      </button>
                    </div>
                  </div>
                ) : null}

                {showAddChapter ? (
                  <form className="inline-form-box" onSubmit={handleAddChapter} noValidate>
                    <div className="inline-row">
                      <div className="form-field" style={{ flex: 3, minWidth: 200 }}>
                        <label className="form-label" htmlFor="new-chapter-name">
                          Tên chương mới
                        </label>
                        <input
                          id="new-chapter-name"
                          type="text"
                          className={`form-input form-input-sm${createChapterError ? ' has-error' : ''}`}
                          placeholder="Ví dụ: Khóa chính và khóa ngoại"
                          value={chapterName}
                          onChange={(e) => {
                            setChapterName(e.target.value);
                            if (createChapterError) setCreateChapterError(null);
                          }}
                          disabled={creatingChapter}
                          autoFocus
                        />
                      </div>

                      <div className="form-field" style={{ flex: 1, minWidth: 120 }}>
                        <label className="form-label" htmlFor="new-chapter-position">
                          Thứ tự (tùy chọn)
                        </label>
                        <input
                          id="new-chapter-position"
                          type="number"
                          min={1}
                          step={1}
                          className="form-input form-input-sm"
                          placeholder="Tự nối tiếp"
                          value={chapterPosition}
                          onChange={(e) => {
                            setChapterPosition(e.target.value);
                            if (createChapterError) setCreateChapterError(null);
                          }}
                          disabled={creatingChapter}
                        />
                      </div>

                      <div style={{ display: 'flex', gap: 8 }}>
                        <button
                          type="submit"
                          className="btn btn-primary btn-sm"
                          disabled={creatingChapter}
                        >
                          {creatingChapter ? (
                            <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                          ) : (
                            <Check size={15} />
                          )}
                          <span>Lưu chương</span>
                        </button>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => setShowAddChapter(false)}
                          disabled={creatingChapter}
                        >
                          Hủy
                        </button>
                      </div>
                    </div>
                    {createChapterError ? <ErrorAlert message={createChapterError} /> : null}
                  </form>
                ) : null}

                {courseDetail.chapters.length === 0 ? (
                  <EmptyState
                    icon={<Layers size={24} />}
                    title="Môn học này chưa có chương nào"
                    description="Thêm chương đầu tiên để phân chia kiến thức theo từng phần rõ ràng."
                    action={
                      <button
                        type="button"
                        className="btn btn-primary"
                        onClick={() => setShowAddChapter(true)}
                      >
                        <Plus size={16} />
                        <span>Thêm chương đầu tiên</span>
                      </button>
                    }
                  />
                ) : filteredChapters.length === 0 ? (
                  <div style={{ padding: '24px 12px', textAlign: 'center', color: '#64748b' }}>
                    Không có chương nào khớp với từ khóa &ldquo;{searchQuery}&rdquo;.
                  </div>
                ) : (
                  <div className="chapter-cards-list">
                    {filteredChapters.map((chapter) => {
                      const isEditing = editingChapterId === chapter.id;
                      return (
                        <article key={chapter.id} className="chapter-card">
                          {isEditing ? (
                            <form
                              className="form-stack"
                              style={{ gap: 10 }}
                              onSubmit={(e) => handleRenameChapterSubmit(e, chapter.id)}
                              noValidate
                            >
                              <div className="inline-row">
                                <span className="pill pill-blue" style={{ alignSelf: 'center' }}>
                                  Chương {chapter.position}
                                </span>
                                <div className="form-field">
                                  <input
                                    type="text"
                                    aria-label={`Đổi tên chương ${chapter.position}`}
                                    className={`form-input form-input-sm${chapterRenameError ? ' has-error' : ''}`}
                                    value={chapterNameDraft}
                                    onChange={(e) => {
                                      setChapterNameDraft(e.target.value);
                                      if (chapterRenameError) setChapterRenameError(null);
                                    }}
                                    disabled={savingChapterName}
                                    autoFocus
                                  />
                                </div>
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
                            <div className="chapter-card-row">
                              <div className="chapter-card-info">
                                <h3 className="chapter-card-title">{chapter.name}</h3>
                                <span className="chapter-card-sub">
                                  Chương {chapter.position} •{' '}
                                  {chapter.hasLecture
                                    ? `Đã lưu bài giảng (${chapter.lectureCharCount.toLocaleString('vi-VN')} ký tự)`
                                    : 'Chưa có nội dung bài giảng'}{' '}
                                  • Sinh đề AI sắp ra mắt
                                </span>
                              </div>

                              <div className="chapter-card-actions">
                                <button
                                  type="button"
                                  className={
                                    chapter.hasLecture
                                      ? 'btn btn-secondary btn-sm'
                                      : 'btn btn-primary btn-sm'
                                  }
                                  onClick={() =>
                                    navigate(
                                      `/courses/${courseDetail.id}/chapters/${chapter.id}/lecture`,
                                    )
                                  }
                                >
                                  <FileText size={15} />
                                  <span>{chapter.hasLecture ? 'Mở & Sửa bài giảng' : 'Soạn bài giảng'}</span>
                                </button>

                                <button
                                  type="button"
                                  className="btn btn-secondary btn-sm"
                                  onClick={() => startRenameChapter(chapter)}
                                >
                                  <Pencil size={15} />
                                  <span>Đổi tên</span>
                                </button>

                                {confirmDeleteChapterId === chapter.id ? (
                                  <div style={{ display: 'inline-flex', gap: 6, alignItems: 'center' }}>
                                    <button
                                      type="button"
                                      className="btn btn-danger-outline btn-sm"
                                      disabled={deletingChapterId === chapter.id}
                                      onClick={() => void handleConfirmDeleteChapter(chapter.id)}
                                    >
                                      {deletingChapterId === chapter.id ? (
                                        <span className="spinner spinner-sm" aria-hidden="true" />
                                      ) : (
                                        <Trash2 size={14} />
                                      )}
                                      <span>Xác nhận</span>
                                    </button>
                                    <button
                                      type="button"
                                      className="btn btn-secondary btn-sm"
                                      disabled={deletingChapterId === chapter.id}
                                      onClick={() => setConfirmDeleteChapterId(null)}
                                    >
                                      Hủy
                                    </button>
                                  </div>
                                ) : (
                                  <button
                                    type="button"
                                    className="btn btn-ghost btn-sm"
                                    onClick={() => {
                                      setActionError(null);
                                      setConfirmDeleteChapterId(chapter.id);
                                    }}
                                    title="Xóa chương này"
                                    aria-label={`Xóa chương ${chapter.position}`}
                                  >
                                    <Trash2 size={15} />
                                  </button>
                                )}
                              </div>
                            </div>
                          )}
                        </article>
                      );
                    })}
                  </div>
                )}
              </>
            )}
          </section>
        </div>
      )}

      {/* Create Course Modal */}
      {showCreateModal ? (
        <div
          className="modal-backdrop"
          role="dialog"
          aria-modal="true"
          aria-labelledby="create-course-modal-title"
          onClick={() => {
            if (!creatingCourse) setShowCreateModal(false);
          }}
        >
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h2 id="create-course-modal-title" className="modal-title">
                Thêm môn học mới
              </h2>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                onClick={() => setShowCreateModal(false)}
                disabled={creatingCourse}
                aria-label="Đóng hộp thoại"
              >
                <X size={18} />
              </button>
            </div>

            <form className="form-stack" onSubmit={handleCreateCourse} noValidate>
              {createCourseError ? <ErrorAlert message={createCourseError} /> : null}

              <div className="form-field">
                <label className="form-label" htmlFor="modal-course-name">
                  Tên môn học
                </label>
                <input
                  id="modal-course-name"
                  type="text"
                  className={`form-input${createCourseError ? ' has-error' : ''}`}
                  placeholder="Ví dụ: Cơ sở dữ liệu"
                  value={newCourseName}
                  onChange={(e) => {
                    setNewCourseName(e.target.value);
                    if (createCourseError) setCreateCourseError(null);
                  }}
                  disabled={creatingCourse}
                  autoFocus
                />
                <span className="field-hint">
                  Bạn có thể đổi tên môn hoặc thêm chương bất cứ lúc nào sau khi tạo.
                </span>
              </div>

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setShowCreateModal(false)}
                  disabled={creatingCourse}
                >
                  Hủy
                </button>
                <button type="submit" className="btn btn-primary" disabled={creatingCourse}>
                  {creatingCourse ? (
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
            </form>
          </div>
        </div>
      ) : null}
    </div>
  );
}
