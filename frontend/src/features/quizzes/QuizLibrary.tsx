import { Globe, History, Play, Sparkles, Pencil, Plus, Trash2 } from 'lucide-react';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import { useToast } from '../../shared/components/ToastProvider';
import { listCourses } from '../courses/api/coursesApi';
import type { CourseSummary } from '../courses/types';
import { PersonalEditor } from './PersonalEditor';
import { useEffect, useState } from 'react';
import { CommunityDialog, statusLabels } from './CommunityBank';
import { submissions, type Submission } from './communityApi';
import { Link } from 'react-router-dom';
import { ErrorAlert } from '../../shared/components/Alerts';
import { deletePersonal, listQuizzes, type QuizSummary } from './quizApi';
import { loadHistory, type Attempt } from './attemptApi';
import { QuizLoader } from './QuizLoader';

export function PlayLink({ id, again = false }: { id: number; again?: boolean }) {
  return (
    <Link className="btn btn-primary btn-sm" to={'/quizzes/' + id + '/practice'}>
      <Play size={15} />{again ? 'Làm lại' : 'Làm bài'}
    </Link>
  );
}

export function QuizLibrary() {
  const notify = useToast();
  const [editor, setEditor] = useState<QuizSummary | 'new'>();
  const [remove, setRemove] = useState<QuizSummary>();
  const [courses, setCourses] = useState<CourseSummary[]>([]);
  const [courseError, setCourseError] = useState(false);
  const [search, setSearch] = useState('');
  const [filter, setFilter] = useState('');
  const [version, setVersion] = useState(0);
  const normalize = (v: string) => v.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replaceAll('đ', 'd').trim();
  const names = new Map(courses.map(c => [c.id, c.name]));
  const term = normalize(search);
  const [share, setShare] = useState<QuizSummary>();
  const [sent, setSent] = useState<Map<number, Submission['status']>>();
  const [statusError, setStatusError] = useState(false);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    setCourseError(false);
    listCourses(controller.signal).then(items => {
      if (!controller.signal.aborted) setCourses(items);
    }).catch(() => { if (!controller.signal.aborted) setCourseError(true); });
    setStatusError(false);
    submissions(controller.signal).then(items => {
      if (!controller.signal.aborted) setSent(new Map(items.map(item => [item.quizId, item.status])));
    }).catch(() => {
      if (!controller.signal.aborted) setStatusError(true);
    });
    return () => controller.abort();
  }, [retry]);
  return (
    <div className="quiz-page section-stack">
      <header className="page-header banner-book tint-sky">
        <div>
          <h1 className="page-title">Kho đề cá nhân</h1>
          <p className="page-subtitle">Luyện lại đề đã lưu. Mỗi lần nộp có kết quả riêng.</p>
        </div>
        <div className="quiz-actions">
          <button className="btn btn-primary" onClick={() => setEditor('new')}><Plus size={16} /> Tạo đề thủ công</button>
          <Link className="btn btn-ai" to="/create-quiz"><Sparkles size={16} />Tạo đề AI</Link>
        </div>
      </header>
      <div className="quiz-actions">
        <Link to="/history" className="btn btn-secondary btn-sm"><History size={16} /> Lịch sử làm bài</Link>
        <Link to="/question-bank?tab=classes" className="btn btn-secondary btn-sm">Kho đề lớp</Link>
        <Link to="/question-bank?tab=community" className="btn btn-secondary btn-sm"><Globe size={16} /> Kho đề cộng đồng</Link>
      </div>
      {statusError && <ErrorAlert message="Chưa tải được trạng thái chia sẻ. Bạn vẫn có thể làm đề cá nhân."
        action={<button className="btn btn-secondary btn-sm" onClick={() => setRetry(v => v + 1)}>Thử lại</button>} />}
      {courseError && <ErrorAlert message="Không tải được danh sách môn học."
        action={<button className="btn btn-secondary btn-sm" onClick={() => setRetry(v => v + 1)}>Thử lại</button>} />}
      <QuizLoader key={version} load={listQuizzes}>{(quizzes: QuizSummary[]) => {
        const visible = quizzes.filter(q => normalize(q.title).includes(term)
          && (!filter || String(q.courseId ?? 'none') === filter));
        return <section className="card quiz-panel">
          <h2>Đề đã lưu <span className="pill pill-blue">{visible.length}</span></h2>
          <div className="library-filters">
            <input type="search" aria-label="Tìm tên đề" placeholder="Tìm tên đề…" className="form-input"
              value={search} onChange={e => setSearch(e.target.value)} />
            <select aria-label="Lọc theo môn" className="form-input" value={filter} onChange={e => setFilter(e.target.value)}>
              <option value="">Tất cả môn học</option>
              <option value="none">Chưa phân môn</option>
              {courses.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </div>
          {!quizzes.length ? <p>Bạn chưa có đề nào. Hãy tự soạn hoặc tạo đề bằng AI.</p> :
            !visible.length && <p>Không tìm thấy đề. Hãy đổi tên tìm kiếm hoặc môn học.</p>}
          {visible.map(quiz => {
            const status = sent?.get(quiz.id);
            return <div key={quiz.id} className="quiz-item practice-row">
              <span><strong>{quiz.title}</strong>
                <small>{quiz.courseId && names.get(quiz.courseId) ? names.get(quiz.courseId) + ' · ' : ''}
                  {quiz.sourceName} · {quiz.count} câu · {new Date(quiz.createdAt).toLocaleDateString('vi-VN')}</small>
              </span>
              <div className="quiz-actions">
                {status ? <Link className="btn btn-secondary btn-sm" to="/question-bank?tab=community&mine=1">
                  {statusLabels[status]} · Cộng đồng
                </Link> : <button className="btn btn-secondary btn-sm" disabled={!sent} onClick={() => setShare(quiz)}>
                  <Globe size={15} /> {!sent && !statusError ? 'Đang kiểm tra…' : 'Gửi lên cộng đồng'}
                </button>}
                <button className="btn btn-secondary btn-sm" aria-label={'Sửa đề ' + quiz.title}
                  onClick={() => setEditor(quiz)}><Pencil size={16} /> Sửa</button>
                <button className="btn btn-danger-outline btn-sm" aria-label={'Xóa đề ' + quiz.title}
                  onClick={() => setRemove(quiz)}><Trash2 size={16} /> Xóa</button>
                <PlayLink id={quiz.id} />
              </div>
            </div>;
          })}
        </section>;
      }}</QuizLoader>
      {editor && <PersonalEditor quiz={editor === 'new' ? undefined : editor} courses={courses}
        onClose={() => setEditor(undefined)} onSaved={() => {
          setEditor(undefined); setSearch(''); setFilter(''); setVersion(v => v + 1);
        }} />}
      {remove && <ConfirmDialog title="Xóa đề cá nhân?" confirmLabel="Xóa đề" onClose={() => setRemove(undefined)}
        description={'“' + remove.title + '” sẽ biến mất khỏi kho cá nhân. Lịch sử và bản gửi cộng đồng vẫn giữ nguyên. Bạn có thể gỡ riêng trong Đề đã gửi.'}
        onConfirm={async () => {
          await deletePersonal(remove.id);
          notify('Đã xóa đề khỏi kho cá nhân.');
          setVersion(v => v + 1);
        }} />}
      {share && <CommunityDialog mode="share" id={share.id} title={share.title} onClose={() => setShare(undefined)}
        onSent={item => setSent(old => new Map(old).set(item.quizId, item.status))} />}
    </div>
  );
}

export function formatAttemptDate(iso: string) {
  return new Date(iso).toLocaleString('vi-VN');
}

export function HistoryPage() {
  return (
    <div className="quiz-page section-stack">
      <header className="page-header banner-timer tint-sky">
        <div><h1 className="page-title">Lịch sử làm bài</h1>
          <p className="page-subtitle">Mở từng lượt để xem đáp án, lời giải và nguồn bài giảng.</p>
        </div>
        <Link className="btn btn-primary" to="/question-bank">Đến kho đề</Link>
      </header>
      <QuizLoader load={loadHistory}>{(items: Attempt[]) =>
        <section className="card quiz-panel">
          <h2>Đã nộp · {items.length} lượt</h2>
          {!items.length && <p>Bạn chưa nộp bài nào. Chọn một đề đã lưu trong Kho đề để luyện tập.</p>}
          {items.map(item => (
            <article key={item.id} className="quiz-item practice-row">
              <span><strong>{item.quiz.title}</strong>
                <small>{(item.quiz.bankCohortId || item.quiz.community) && item.quiz.sourceName + ' · '}
                  {formatAttemptDate(item.submittedAt)} · Đúng {item.correctCount}/{item.quiz.count} câu</small>
              </span>
              <div className="quiz-actions">
                <strong className="pill pill-blue">{item.score.toLocaleString('vi-VN')}/10</strong>
                <Link className="btn btn-secondary btn-sm" to={'/history/' + item.id}>Xem kết quả</Link>
                {item.canRetry ? <PlayLink id={item.quiz.id} again /> : item.quiz.community ?
                  <Link className="btn btn-secondary btn-sm" to="/question-bank?tab=community">Kho đề cộng đồng</Link> :
                  !item.quiz.bankCohortId ? <Link className="btn btn-secondary btn-sm" to="/question-bank">Kho cá nhân</Link> :
                  <Link className="btn btn-secondary btn-sm" to={'/question-bank?cohortId=' + item.quiz.bankCohortId}>
                    Kho đề lớp
                  </Link>}
              </div>
            </article>
          ))}
        </section>
      }</QuizLoader>
    </div>
  );
}
