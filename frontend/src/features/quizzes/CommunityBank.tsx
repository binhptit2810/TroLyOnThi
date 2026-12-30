import { ArrowLeft, BookOpen, Globe, Play, Search, X } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError } from '../../shared/api/httpClient';
import { ErrorAlert } from '../../shared/components/Alerts';
import { useToast } from '../../shared/components/ToastProvider';
import { QuestionReview } from './QuestionReview';
import { QuizLoader } from './QuizLoader';
import { getQuiz, type Question } from './quizApi';
import { browse, openCommunity, preview, reviseQuiz, shareQuiz, submissions, withdraw, type Submission } from './communityApi';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import '../cohorts/bank.css';

export const statusLabels = {
  PENDING: 'Chờ duyệt', NEEDS_REVISION: 'Cần sửa', PUBLISHED: 'Đã công bố', HIDDEN: 'Đã ẩn',
};

type DialogProps = { id: number; title: string; onClose: () => void } & (
  { mode: 'preview' } |
  { mode: 'share'; onSent: (item: Submission) => void } |
  { mode: 'edit'; item: Submission; onSent: (item: Submission) => void }
);

export function CommunityDialog(props: DialogProps) {
  const { mode, id, onClose } = props;
  const el = useRef<HTMLDialogElement>(null);
  const notify = useToast();
  const [title, setTitle] = useState(props.title);
  const [questions, setQuestions] = useState<Question[]>(mode === 'edit' ? props.item.editable ?? [] : []);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    const dialog = el.current!;
    dialog.showModal();
    const ctrl = new AbortController();
    if (mode !== 'edit') {
      const request = mode === 'share' ? getQuiz(id, ctrl.signal).then(r => r.questions) : preview(id, ctrl.signal);
      request.then(data => {
        if (!ctrl.signal.aborted) setQuestions(data);
      }).catch(err => {
        if (!ctrl.signal.aborted) setError(err instanceof ApiError ? err.message : 'Không tải được đề. Hãy mở lại.');
      });
    }
    return () => { ctrl.abort(); dialog.close(); };
  }, [id, mode]);

  return <dialog ref={el} className="bank-dialog quiz-page" aria-labelledby="community-heading"
    onCancel={event => { event.preventDefault(); if (!busy) onClose(); }}>
    <form onSubmit={async event => {
      event.preventDefault();
      if (props.mode === 'preview' || busy || !questions.length || !title.trim()) return;
      setBusy(true);
      setError('');
      try {
        const item = props.mode === 'share' ? await shareQuiz(id) : await reviseQuiz(props.item, title.trim(), questions);
        notify('Đã gửi cả đề cho quản trị viên duyệt.');
        props.onSent(item);
        onClose();
      } catch (err) {
        setError(err instanceof ApiError ? err.message : 'Chưa gửi được đề. Vui lòng thử lại.');
        setBusy(false);
      }
    }}>
      <header className="quiz-row">
        <h2 id="community-heading">{mode === 'preview' ? 'Đề cộng đồng' : mode === 'edit' ? 'Sửa đề theo góp ý' : 'Chia sẻ đề cá nhân'}</h2>
        <button type="button" className="bank-close" aria-label="Đóng" disabled={busy} onClick={onClose}><X size={18} /></button>
      </header>
      <div className="bank-body">
        <fieldset className="quiz-fields" disabled={busy}>
          {mode === 'edit' ? <>
            <p className="bank-feedback">{props.item.feedback}</p>
            <label className="form-field"><span className="form-label">Tên đề</span>
              <input required maxLength={180} className="form-input" value={title} onChange={e => setTitle(e.target.value)} />
            </label>
          </> : <h3>{title}</h3>}
          {!questions.length && !error && <p role="status">Đang tải câu hỏi…</p>}
          {mode === 'share' && <p className="quiz-notice">Nếu đã chia sẻ đề này, bản mới thay bản chờ duyệt. Bản công bố chỉ đổi khi quản trị viên duyệt lại.</p>}
          {questions.map((question, i) => <QuestionReview key={i} number={i + 1} question={question} optionalExplanation
            onEdit={mode === 'edit' ? updated => setQuestions(old => old.map((q, j) => j === i ? updated : q)) : undefined} />)}
        </fieldset>
      </div>
      <footer>
        {error && <ErrorAlert message={error} />}
        {mode !== 'preview' && questions.length > 0 && <label className="community-consent">
          <input required type="checkbox" disabled={busy} />
          <span>Tôi đồng ý gửi cả đề cho quản trị viên. Sau khi duyệt, mọi học viên đăng nhập sẽ xem được tên đề,
            {' '}{questions.length} câu hỏi, phương án, đáp án, lời giải và trích dẫn ở trên.</span>
        </label>}
        <div className="quiz-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose} disabled={busy}>
            {mode === 'preview' ? 'Đóng' : 'Hủy'}
          </button>
          {mode !== 'preview' && <button className="btn btn-primary" disabled={busy || !questions.length || !title.trim()}>
            {busy ? 'Đang gửi…' : mode === 'edit' ? 'Gửi lại cả đề' : 'Gửi duyệt cả đề'}
          </button>}
        </div>
      </footer>
    </form>
  </dialog>;
}

export function CommunityBank() {
  const [params, setParams] = useSearchParams();
  const mine = params.get('mine') === '1';
  const [revision, setRevision] = useState(0);
  const [editing, setEditing] = useState<Submission>();
  const [removing, setRemoving] = useState<Submission>();
  const notify = useToast();
  return <div className="quiz-page section-stack bank-page">
    <header className="page-header banner-book tint-sky">
      <div><h1 className="page-title">Kho đề cộng đồng</h1>
        <p className="page-subtitle">Đề do học viên chia sẻ và được quản trị viên duyệt. Đề lớp luôn giữ riêng trong lớp.</p>
      </div>
      <Link className="btn btn-secondary btn-sm" to="/question-bank"><ArrowLeft size={16} /> Kho đề cá nhân</Link>
    </header>
    <div className="quiz-row">
      <div className="bank-tabs" role="group" aria-label="Kho đề cộng đồng">
        <button aria-pressed={!mine} onClick={() => setParams({ tab: 'community' })}>Đề đã duyệt</button>
        <button aria-pressed={mine} onClick={() => setParams({ tab: 'community', mine: '1' })}>Đề đã gửi</button>
      </div>
      <Link className="btn btn-primary" to="/question-bank"><Globe size={16} /> Chọn đề cá nhân để chia sẻ</Link>
    </div>
    {mine ? <QuizLoader load={submissions} key={revision}>{items =>
      <section className="card quiz-panel">
        <h2>Đề đã gửi <span className="pill pill-blue">{items.length}</span></h2>
        {!items.length && <p>Bạn chưa gửi đề nào lên cộng đồng.</p>}
        {items.map(item => <article className="bank-row" key={item.id}>
          <div><strong>{item.title}</strong>
            {item.feedback && <p className="bank-feedback">Góp ý của quản trị viên<br />{item.feedback}</p>}
          </div>
          <span className={'bank-status bank-status-' + item.status}>{statusLabels[item.status]}</span>
          {item.editable && <button className="btn btn-secondary btn-sm" onClick={() => setEditing(item)}>Sửa và gửi lại</button>}
          {item.status !== 'HIDDEN' && <button className="btn btn-danger-outline btn-sm" onClick={() => setRemoving(item)}>
            {item.status === 'PUBLISHED' ? 'Gỡ khỏi cộng đồng' : 'Rút bản gửi'}
          </button>}
        </article>)}
      </section>}
    </QuizLoader> : <Catalogue />}
    {removing && <ConfirmDialog title={removing.status === 'PUBLISHED' ? 'Gỡ khỏi cộng đồng?' : 'Rút bản gửi?'}
      description={'Gỡ bản “' + removing.title + '”. Đề cá nhân và kết quả đã nộp vẫn được giữ. Các bản gửi khác không thay đổi.'}
      confirmLabel="Xác nhận gỡ" onClose={() => setRemoving(undefined)}
      onConfirm={async () => {
        await withdraw(removing.id);
        notify('Đã gỡ bản gửi.');
        setRevision(v => v + 1);
      }} />}
    {editing && <CommunityDialog mode="edit" item={editing} id={editing.id} title={editing.title}
      onSent={() => setRevision(v => v + 1)} onClose={() => setEditing(undefined)} />}
  </div>;
}

function Catalogue() {
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [selected, setSelected] = useState<{ id: number; title: string }>();
  const [starting, setStarting] = useState<number>();
  const [error, setError] = useState('');
  const request = useRef<AbortController | null>(null);
  useEffect(() => () => request.current?.abort(), []);
  const load = useCallback((signal: AbortSignal) => browse(search, page, signal), [search, page]);

  async function start(id: number) {
    if (starting) return;
    const ctrl = new AbortController();
    request.current = ctrl;
    setStarting(id);
    setError('');
    try {
      const quiz = await openCommunity(id, ctrl.signal);
      if (!ctrl.signal.aborted) void navigate('/quizzes/' + quiz.id + '/practice');
    } catch (err) {
      if (ctrl.signal.aborted) return;
      setError(err instanceof ApiError ? err.message : 'Không mở được đề. Vui lòng thử lại.');
      setStarting(undefined);
    }
  }

  return <section className="card quiz-panel">
    <form className="community-search" onSubmit={event => {
      event.preventDefault();
      setSearch(String(new FormData(event.currentTarget).get('search')).trim());
      setPage(0);
    }}>
      <input type="search" name="search" className="form-input" aria-label="Tìm đề cộng đồng"
        placeholder="Tìm theo tên đề…" maxLength={180} onChange={event => {
          if (!event.target.value) { setPage(0); setSearch(''); }
        }} />
      <button className="btn btn-secondary"><Search size={16} /> Tìm</button>
    </form>
    {error && <ErrorAlert message={error} />}
    <QuizLoader load={load}>{data => <>
      <h2><BookOpen size={20} /> Đề luyện tập <span className="pill pill-blue">{data.total}</span></h2>
      {!data.items.length && <p>{search ? 'Không tìm thấy đề phù hợp.' : 'Chưa có đề cộng đồng được công bố.'}</p>}
      {data.items.map(item => <article key={item.id} className="bank-row">
        <div><strong>{item.title}</strong>
          <small>{item.count} câu · Công bố {new Date(item.publishedAt).toLocaleDateString('vi-VN')}</small>
        </div>
        <button className="btn btn-secondary btn-sm" onClick={() => setSelected(item)}>Xem đề và đáp án</button>
        <button className="btn btn-primary btn-sm" disabled={!!starting} onClick={() => void start(item.id)}>
          <Play size={15} /> {starting === item.id ? 'Đang mở…' : 'Làm bài'}
        </button>
      </article>)}
      {(page > 0 || data.pages > 1) && <div className="quiz-row">
        <button className="btn btn-secondary" disabled={!page} onClick={() => setPage(page - 1)}>Trang trước</button>
        <span>Trang {page + 1} / {data.pages}</span>
        <button className="btn btn-secondary" disabled={page + 1 >= data.pages} onClick={() => setPage(page + 1)}>Trang sau</button>
      </div>}
    </>}</QuizLoader>
    {selected && <CommunityDialog mode="preview" id={selected.id} title={selected.title} onClose={() => setSelected(undefined)} />}
  </section>;
}
