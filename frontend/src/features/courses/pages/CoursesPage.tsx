import {
  ArrowUpRight, BookOpen, ChevronDown, FilePenLine, FileText, Layers, Pencil, Plus, Search, Trash2,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import { useToast } from '../../../shared/components/ToastProvider';
import * as api from '../api/coursesApi';
import { CourseDialog, type Target } from '../components/CourseDialog';
import type { Chapter, CourseDetail, CourseSummary } from '../types';

const fold = (text: string) => text.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd').trim();
const number = (value: number) => String(value).padStart(2, '0');
const editLabels = { course: 'môn học', session: 'buổi học', lesson: 'bài học' };

function Tools({ item, open }: { item: Omit<Target, 'action'>; open: (target: Target) => void }) {
  const label = editLabels[item.kind] + ' ' + item.name;
  return (
    <div className="library-tools">
      <button className="library-tool" aria-label={'Sửa ' + label}
        title={item.kind === 'lesson' ? 'Đổi tên hoặc chuyển buổi' : 'Đổi tên'}
        onClick={() => open({ ...item, action: 'edit' })}><Pencil size={16} /></button>
      <button className="library-tool danger" aria-label={'Xóa ' + label} title="Xóa"
        onClick={() => open({ ...item, action: 'delete' })}><Trash2 size={16} /></button>
    </div>
  );
}

function Filter({ label, value, change }: { label: string; value: string; change: (s: string) => void }) {
  return (
    <label className="search-box">
      <Search className="search-box-icon" size={17} />
      <input className="search-input" type="search" placeholder={label} aria-label={label}
        value={value} onChange={event => change(event.target.value)} />
    </label>
  );
}

export function CoursesPage() {
  const { courseId } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const notify = useToast();
  const [courses, setCourses] = useState<CourseSummary[] | null>(null);
  const [detail, setDetail] = useState<CourseDetail | null>(null);
  const [listError, setListError] = useState('');
  const [error, setError] = useState('');
  const [revision, setRevision] = useState(0);
  const [subject, setSubject] = useState('');
  const [query, setQuery] = useState('');
  const [target, setTarget] = useState<Target | null>(null);
  const [closed, setClosed] = useState<number[]>([]);
  const id = courseId ? Number(courseId) : courses?.[0]?.id;
  const course = detail?.id === id ? detail : null;
  const activeCourse = courses?.find(item => item.id === id);
  const focus = Number(params.get('session'));
  const refresh = () => setRevision(previous => previous + 1);

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    setListError('');
    api.listCourses(signal).then(data => {
      if (!signal.aborted) setCourses(data);
    }).catch(err => {
      if (!signal.aborted) setListError(err instanceof ApiError ? err.message : 'Không thể tải danh sách môn học.');
    });
    return () => controller.abort();
  }, [revision]);

  useEffect(() => {
    setClosed([]);
    setQuery('');
    setTarget(null);
  }, [id]);

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    setDetail(null);
    setError('');
    if (id === undefined) return;
    if (!Number.isSafeInteger(id) || id < 1) {
      setError('Đường dẫn môn học không hợp lệ.');
      return;
    }
    api.getCourseDetail(id, signal).then(data => {
      if (!signal.aborted) setDetail(data);
    }).catch(err => {
      if (!signal.aborted) setError(err instanceof ApiError ? err.message : 'Không thể tải buổi học.');
    });
    return () => controller.abort();
  }, [id, revision]);

  useEffect(() => {
    if (course && focus) {
      setClosed(previous => previous.filter(value => value !== focus));
      document.getElementById('session-' + focus)?.scrollIntoView({ block: 'nearest' });
    }
  }, [course, focus]);

  useEffect(() => {
    const item = document.querySelector<HTMLElement>('.library-index [aria-current]');
    if (item && window.matchMedia('(max-width: 820px)').matches) {
      const list = item.parentElement!;
      list.scrollLeft = item.offsetLeft - list.offsetLeft - 2;
    }
  }, [activeCourse, subject]);

  async function save(name: string, sessionId: number, position?: number) {
    if (!target) return;
    const { kind, action, id: itemId } = target;
    if (kind === 'course') {
      if (action === 'create') {
        const created = await api.createCourse(name);
        setSubject('');
        navigate('/courses/' + created.id);
      } else if (action === 'edit') {
        await api.renameCourse(itemId!, name);
      } else {
        await api.deleteCourse(itemId!);
        setCourses(items => items?.filter(item => item.id !== itemId) ?? []);
        navigate('/courses', { replace: true });
      }
    } else if (course) {
      let destination = sessionId;
      if (kind === 'session') {
        if (action === 'create') destination = (await api.createSession(course.id, name)).id;
        else if (action === 'edit') destination = (await api.renameSession(course.id, itemId!, name)).id;
        else await api.deleteSession(course.id, itemId!);
      } else if (action === 'create') {
        const lesson = await api.createChapter(course.id, { name, sessionId, position });
        notify('Đã tạo bài học.');
        navigate(`/courses/${course.id}/chapters/${lesson.id}/lecture`);
        return;
      } else if (action === 'edit') {
        await api.renameChapter(course.id, itemId!, name, sessionId);
      } else {
        await api.deleteChapter(course.id, itemId!);
      }
      setQuery('');
      if (action === 'delete') setClosed(ids => ids.filter(value => value !== itemId));
      navigate('/courses/' + course.id + (destination ? '?session=' + destination : ''), { replace: true });
    } else {
      throw new Error();
    }
    notify('Đã ' + ({ create: 'tạo', edit: 'cập nhật', delete: 'xóa' })[action] + ' ' + editLabels[kind] + '.');
    refresh();
  }

  const newCourse = () => setTarget({ kind: 'course', action: 'create' });
  const newSession = () => setTarget({ kind: 'session', action: 'create' });
  const filtered = courses?.filter(item => fold(item.name).includes(fold(subject))) ?? [];
  const bySession = new Map<number, Chapter[]>();
  for (const lesson of course?.chapters ?? []) {
    const list = bySession.get(lesson.sessionId) ?? [];
    list.push(lesson);
    bySession.set(lesson.sessionId, list);
  }
  const keyword = fold(query);
  const groups = course?.sessions.map((group, index) => {
    const lessons = bySession.get(group.id) ?? [];
    const matched = fold(group.name).includes(keyword);
    const visible = lessons.filter(lesson => matched || fold(lesson.name).includes(keyword));
    return { group, index, lessons, visible, matched };
  }).filter(row => row.matched || row.visible.length) ?? [];
  const retry = <button className="btn btn-secondary" onClick={refresh}>Thử lại</button>;

  return (
    <div className="library section-stack">
      <div className="study-heading">
        <h1 className="page-title">Môn học</h1>
        <button className="btn btn-primary" onClick={newCourse}><Plus size={18} /> Thêm môn học</button>
      </div>
      {listError && <ErrorAlert message={listError} action={retry} />}
      {!courses ? !listError && <LoadingState label="Đang tải môn học…" /> : courses.length === 0 ? (
        <div className="library-start">
          <img src="/hoc-vui/mascot.svg" alt="" />
          <h2>Tạo môn học đầu tiên</h2>
          <p>Chia môn học thành từng buổi. Trong mỗi buổi, bạn có thể thêm nhiều bài học và tài liệu.</p>
          <button className="btn btn-primary" onClick={newCourse}><Plus size={18} /> Tạo môn học</button>
        </div>
      ) : (
        <div className="library-grid">
          <aside className="library-index">
            <h2>Môn của bạn <span>{courses.length}</span></h2>
            <Filter label="Tìm môn học" value={subject} change={setSubject} />
            <nav aria-label="Danh sách môn học">
              {filtered.map(item => (
                <Link key={item.id} to={'/courses/' + item.id} aria-current={item.id === id ? 'page' : undefined}>
                  <i><BookOpen size={20} /></i>
                  <span>{item.name}<small>{item.sessionCount} buổi · {item.chapterCount} bài học</small></span>
                </Link>
              ))}
              {!filtered.length && <p>Không có môn phù hợp.</p>}
            </nav>
          </aside>
          <section className="library-main" aria-label="Nội dung môn học">
            {error ? <ErrorAlert message={error} action={retry} /> : !course ? <LoadingState label="Đang tải buổi học…" /> : (
              <>
                <header className="library-cover">
                  <div>
                    <div className="library-kicker"><Layers size={16} /> {course.sessions.length} buổi học <span>·</span> {course.chapters.length} bài học</div>
                    <h2>{course.name}</h2>
                    <div className="library-row">
                      <button className="btn btn-primary" onClick={newSession}><Plus size={17} /> Thêm buổi học</button>
                      <Tools open={setTarget} item={{ kind: 'course', id: course.id, name: course.name,
                        warning: `Toàn bộ ${course.sessions.length} buổi, ${course.chapters.length} bài học và tài liệu trong môn sẽ bị xóa.` }} />
                    </div>
                  </div>
                  <img src="/hoc-vui/mascot.svg" alt="" />
                </header>
                {!course.sessions.length ? (
                  <EmptyState icon={<Layers size={25} />} title="Bắt đầu với buổi học đầu tiên"
                    description="Đặt tên buổi học theo chủ đề hoặc ngày học, sau đó thêm từng bài vào buổi."
                    action={<button className="btn btn-secondary" onClick={newSession}>Tạo buổi học</button>} />
                ) : (
                  <div className="library-filter">
                    <Filter label="Tìm buổi hoặc bài học" value={query} change={setQuery} />
                    {!keyword && <button onClick={() => setClosed(closed.length ? [] : course.sessions.map(g => g.id))}>
                      {closed.length ? 'Mở tất cả' : 'Thu gọn'}
                    </button>}
                  </div>
                )}
                {!!course.sessions.length && !groups.length && (
                  <EmptyState icon={<Search size={24} />} title="Không tìm thấy nội dung"
                    description="Thử tên buổi hoặc tên bài khác." action={<button className="btn btn-secondary" onClick={() => setQuery('')}>Xóa tìm kiếm</button>} />
                )}
                {groups.map(({ group, index, lessons, visible }) => {
                  const expanded = !!keyword || !closed.includes(group.id);
                  return (
                    <article key={group.id} id={'session-' + group.id}
                      className={'library-session tone-' + (index % 4) + (focus === group.id ? ' current' : '')}>
                      <div className="library-session-head">
                        <button className="library-toggle" aria-expanded={expanded} disabled={!!keyword}
                          onClick={() => setClosed(ids => expanded ? [...ids, group.id] : ids.filter(n => n !== group.id))}>
                          <b>{number(index + 1)}</b>
                          <span><small>Buổi {index + 1} · {lessons.length} bài học</small>{group.name}</span>
                          {!keyword && <ChevronDown size={17} />}
                        </button>
                        <Tools open={setTarget} item={{ kind: 'session', id: group.id, name: group.name,
                          warning: lessons.length ? `Cả ${lessons.length} bài học và tài liệu trong buổi sẽ bị xóa.` : '' }} />
                      </div>
                      {expanded && (
                        <div className="library-list">
                          {visible.map(lesson => (
                            <div key={lesson.id} className="library-lesson">
                              <Link to={`/courses/${course.id}/chapters/${lesson.id}/lecture`}>
                                <i>{lesson.hasLecture ? <FileText size={18} /> : <FilePenLine size={18} />}</i>
                                <span>{lesson.name}
                                  <small>{lesson.hasLecture
                                    ? lesson.lectureCharCount
                                      ? lesson.lectureCharCount.toLocaleString('vi-VN') + ' ký tự'
                                      : 'Đã có hình ảnh'
                                    : 'Chưa soạn bài'}</small>
                                </span>
                                <ArrowUpRight size={16} />
                              </Link>
                              <Tools open={setTarget} item={{ kind: 'lesson', id: lesson.id, sessionId: group.id,
                                name: lesson.name, warning: 'Nội dung và ảnh của bài cũng sẽ bị xóa.' }} />
                            </div>
                          ))}
                          <button className="library-add" aria-label={'Thêm bài học vào ' + group.name}
                            onClick={() => setTarget({ kind: 'lesson', action: 'create', sessionId: group.id })}>
                            <Plus size={17} /> {lessons.length ? 'Thêm bài học' : 'Thêm bài học đầu tiên'}
                          </button>
                        </div>
                      )}
                    </article>
                  );
                })}
              </>
            )}
          </section>
        </div>
      )}
      {target && <CourseDialog target={target} sessions={course?.sessions ?? []} onClose={() => setTarget(null)} onSubmit={save} />}
    </div>
  );
}
