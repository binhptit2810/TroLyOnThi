import { ArrowLeft, BookOpen, ClipboardList, FilePlus2, Play, Sparkles, Users } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { LoadingState } from '../../../shared/components/States';
import { QuizLibrary } from '../../quizzes/QuizLibrary';
import { ModerationPage } from '../../admin/pages/ModerationPage';
import { CommunityBank } from '../../quizzes/CommunityBank';
import { QuizLoader } from '../../quizzes/QuizLoader';
import { ContributionDialog } from '../ContributionDialog';
import { loadBank, loadContributions, openSet, type Bank, type Receipt } from '../api/bankApi';
import { useStudentCohorts } from '../useCohorts';
import '../bank.css';

const statuses = {
  PENDING: 'Chờ duyệt', PUBLISHED: 'Đã công bố', NEEDS_REVISION: 'Cần sửa', HIDDEN: 'Đã ẩn',
};

export function CohortBankPage() {
  const [params, setParams] = useSearchParams();
  const id = params.get('cohortId');
  const { cohorts, loading, error, loadCohorts } = useStudentCohorts();
  const selected = cohorts.find(item => String(item.id) === id);

  if (id === null && params.get('tab') === 'community') return <CommunityBank />;
  if (id === null && params.get('tab') !== 'classes') return <QuizLibrary />;
  if (loading) return <LoadingState label="Đang kiểm tra lớp học phần…" />;
  if (error) return <ErrorAlert message={error} action={
    <button className="btn btn-secondary" onClick={() => void loadCohorts()}>Thử lại</button>
  } />;

  return <div className="quiz-page section-stack bank-page">
    <header className="page-header banner-book tint-sky">
      <div>
        <h1 className="page-title">Kho đề lớp</h1>
        <p className="page-subtitle">{selected ? selected.subjectName + ' · ' + selected.memberCount + ' thành viên'
          : 'Chọn một lớp để luyện đề theo chương và đóng góp câu hỏi.'}</p>
      </div>
      <Link to="/question-bank" className="btn btn-secondary btn-sm"><ArrowLeft size={16} /> Kho đề cá nhân</Link>
    </header>

    {id !== null && !selected && <ErrorAlert message="Lớp không tồn tại hoặc bạn không còn là thành viên." />}
    {cohorts.length ? <section className="card quiz-panel bank-picker">
      <label className="form-field">
        <span className="form-label">Lớp học phần</span>
        <select id="bank-cohort" className="form-input" value={selected?.id ?? ''}
          onChange={e => setParams(e.target.value ? { cohortId: e.target.value } : { tab: 'classes' })}>
          <option value="">Chọn lớp học phần</option>
          {cohorts.map(item => <option key={item.id} value={item.id}>{item.name} · {item.subjectName}</option>)}
        </select>
      </label>
      {selected && <Link className="btn btn-secondary" to={'/study-together#lop-' + selected.id}>
        <Users size={16} /> Xem lớp
      </Link>}
      <Link to="/study-together#tham-gia" className="btn btn-secondary">Tham gia lớp</Link>
    </section> : <div className="card quiz-panel bank-empty">
      <Users size={30} /><h2>Bạn chưa tham gia lớp học phần nào</h2>
      <Link to="/study-together" className="btn btn-primary">Tạo hoặc tham gia lớp</Link>
    </div>}
    {selected && <ClassBank key={selected.id} id={selected.id} owner={selected.memberRole === 'OWNER'} />}
  </div>;
}

function ClassBank({ id, owner }: { id: number; owner: boolean }) {
  const [chapter, setChapter] = useState('');
  const [tab, setTab] = useState<'sets' | 'mine' | 'review' | 'reports'>('sets');
  const [editing, setEditing] = useState<Receipt | 'new'>();
  const [revision, setRevision] = useState(0);
  const list = useCallback((signal: AbortSignal) => loadBank(id, chapter, signal), [id, chapter]);
  const receipts = useCallback((signal: AbortSignal) => loadContributions(id, signal), [id]);

  return <>
    <p className="bank-private"><strong>Lớp riêng tư</strong> · Chỉ thành viên lớp xem được đề đã duyệt.
      Trưởng nhóm duyệt câu hỏi và xử lý báo lỗi.</p>
    <div className="quiz-row">
      <div className="bank-tabs" role="group" aria-label="Nội dung kho đề">
        <button aria-pressed={tab === 'sets'} onClick={() => setTab('sets')}>Đề đã duyệt</button>
        <button aria-pressed={tab === 'mine'} onClick={() => setTab('mine')}>Câu đã gửi</button>
        {owner && <>
          <button aria-pressed={tab === 'review'} onClick={() => setTab('review')}>Duyệt câu hỏi</button>
          <button aria-pressed={tab === 'reports'} onClick={() => setTab('reports')}>Xử lý báo lỗi</button>
        </>}
      </div>
      <button className="btn btn-primary" onClick={() => setEditing('new')}><FilePlus2 size={17} /> Đóng góp câu hỏi</button>
    </div>
    {owner && (tab === 'review' || tab === 'reports') ?
      <ModerationPage key={tab} cohortId={id} reports={tab === 'reports'} /> :
      tab === 'mine' ? <QuizLoader key={'mine-' + revision} load={receipts}>{items =>
      <section className="card quiz-panel">
        <h2><ClipboardList size={20} /> Câu hỏi của bạn <span className="pill pill-blue">{items.length}</span></h2>
        {items.length ? items.map(item => <ReceiptRow key={item.id} item={item} onEdit={() => setEditing(item)} />)
          : <p>Bạn chưa gửi câu hỏi nào cho lớp này.</p>}
      </section>}
    </QuizLoader> : <QuizLoader key={'sets-' + chapter + revision} load={list}>{data =>
      <PublishedSets id={id} data={data} chapter={chapter} filter={setChapter} refresh={() => setRevision(n => n + 1)} />}
    </QuizLoader>}
    <div className="bank-hint">
      <Sparkles size={18} />
      <p>Bạn cũng có thể chọn từng câu để đóng góp cho lớp khi duyệt đề AI.</p>
      <Link className="btn btn-secondary btn-sm" to="/create-quiz">Tạo đề AI</Link>
    </div>
    {editing && <ContributionDialog cohortId={id} chapter={chapter} revision={editing === 'new' ? undefined : editing}
      onClose={() => setEditing(undefined)}
      onSent={() => { setEditing(undefined); setTab('mine'); setRevision(n => n + 1); }} />}
  </>;
}

function ReceiptRow({ item, onEdit }: { item: Receipt; onEdit: () => void }) {
  return <article className="bank-row">
    <div><strong>{item.prompt}</strong><small>{item.chapter} · {new Date(item.submittedAt).toLocaleDateString('vi-VN')}</small>
      {item.feedback && <p className="bank-feedback"><strong>Góp ý của trưởng nhóm</strong><br />{item.feedback}</p>}
    </div>
    <span className={'bank-status bank-status-' + item.status}>{statuses[item.status]}</span>
    {item.editable && <button className="btn btn-secondary btn-sm" onClick={onEdit}>Sửa và gửi lại</button>}
  </article>;
}

function PublishedSets({ id, data, chapter, filter, refresh }: {
  id: number; data: Bank; chapter: string; filter: (name: string) => void; refresh: () => void;
}) {
  const navigate = useNavigate();
  const [starting, setStarting] = useState('');
  const [error, setError] = useState('');
  const active = useRef(false);
  useEffect(() => {
    active.current = true;
    return () => { active.current = false; };
  }, []);

  async function start(key: string) {
    if (starting) return;
    setStarting(key);
    setError('');
    try {
      const quiz = await openSet(id, key);
      if (active.current) void navigate('/quizzes/' + quiz.id + '/practice');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Chưa mở được bộ đề. Vui lòng thử lại.');
      setStarting('');
    }
  }

  return <section className="card quiz-panel">
    <div className="quiz-row">
      <h2><BookOpen size={20} /> Đề luyện tập <span className="pill pill-blue">{data.sets.length}</span></h2>
      <select className="form-input bank-filter" aria-label="Lọc theo chương"
        value={chapter} onChange={e => filter(e.target.value)} disabled={!!starting || !data.chapters.length}>
        <option value="">Tất cả chương</option>
        {data.chapters.map(name => <option key={name} value={name}>{name}</option>)}
      </select>
    </div>
    {error && <ErrorAlert message={error} action={
      <button className="btn btn-secondary btn-sm" onClick={refresh}>Tải lại kho đề</button>} />}
    {!data.sets.length && (chapter ?
      <button className="btn btn-secondary" onClick={() => filter('')}>Xem tất cả chương</button> :
      <div className="bank-empty">
        <img src="/hoc-vui/brand.svg" width={48} height={48} alt="" />
        <h2>Chưa có đề được công bố</h2>
        <p>Đóng góp câu hỏi đầu tiên để cùng xây dựng kho đề cho lớp. Câu được duyệt sẽ xuất hiện ở đây.</p>
      </div>)}
    {data.sets.map(set => <article className="bank-row" key={set.key}>
      <div><strong>{set.chapter} · Đề {set.number}</strong><small>{set.count} câu trắc nghiệm</small></div>
      <button className="btn btn-primary btn-sm" disabled={!!starting} onClick={() => void start(set.key)}
        aria-label={'Làm bài ' + set.chapter + ', đề ' + set.number}>
        <Play size={15} />{starting === set.key ? 'Đang mở…' : 'Làm bài'}
      </button>
    </article>)}
  </section>;
}
