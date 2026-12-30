import { ChevronLeft, ChevronRight, FileCheck2, Flag, RefreshCw, Search } from 'lucide-react';
import { useCallback, useRef, useState } from 'react';
import type { Receipt } from '../../cohorts/api/bankApi';
import { formatAttemptDate } from '../../quizzes/QuizLibrary';
import { QuizLoader } from '../../quizzes/QuizLoader';
import { reportHistory, reportsQueue, reviewQueue, type Item, type Page } from '../api/moderationApi';
import { ModerationDetail } from '../ModerationDetail';
import '../moderation.css';

const labels = {
  PENDING: 'Chờ duyệt', NEEDS_REVISION: 'Cần sửa', PUBLISHED: 'Đã công bố', HIDDEN: 'Đã ẩn',
};
const outcomes = { EDIT: 'Đã sửa', HIDE: 'Đã ẩn', KEEP: 'Giữ nguyên' };

export function ModerationPage({ reports = false, cohortId }: { reports?: boolean; cohortId?: number }) {
  const community = cohortId === undefined;
  const [history, setHistory] = useState(false);
  const [status, setStatus] = useState<Receipt['status']>('PENDING');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [revision, setRevision] = useState(0);
  const load = useCallback((signal: AbortSignal) => reports
    ? reportsQueue(cohortId, page, signal) : reviewQueue(cohortId, page, status, search, signal),
    [cohortId, reports, page, status, search]);
  const loadHistory = useCallback((signal: AbortSignal) => reportHistory(cohortId, page, signal), [cohortId, page]);
  const refresh = () => setRevision(n => n + 1);
  const key = JSON.stringify([cohortId, page, history, revision, status, search]);
  const pagination = (pages: number) => pages > 1 || page > 0 ? <div className="quiz-row">
    <button className="btn btn-secondary btn-sm" disabled={!page} onClick={() => setPage(page - 1)}
      aria-label="Trang trước"><ChevronLeft size={18} /></button>
    <span>Trang {page + 1} / {Math.max(pages, page + 1)}</span>
    <button className="btn btn-secondary btn-sm" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}
      aria-label="Trang sau"><ChevronRight size={18} /></button>
  </div> : null;

  return <div className="quiz-page section-stack moderation">
    {community ? <header className={'page-header ' + (reports ? 'banner-note tint-sky' : 'banner-check tint-sun')}>
      <div>
        <h1 className="page-title">{reports ? 'Báo lỗi cộng đồng' : 'Duyệt đề cộng đồng'}</h1>
        <p className="page-subtitle">{reports ? 'Đối chiếu phản hồi của người học với câu hỏi và nguồn tham khảo.'
          : 'Kiểm tra toàn bộ câu hỏi và nguồn trước khi công bố đề cho mọi học viên.'}</p>
      </div>
      <button className="btn btn-secondary btn-sm" onClick={refresh}><RefreshCw size={16} /> Làm mới</button>
    </header> : <div className="quiz-row">
      <h2>{reports ? 'Báo lỗi trong lớp' : 'Duyệt câu hỏi của lớp'}</h2>
      <button className="btn btn-secondary btn-sm" onClick={refresh}><RefreshCw size={16} /> Làm mới</button>
    </div>}
    {reports ? <div className="bank-tabs" role="group" aria-label="Trạng thái báo lỗi">
      <button aria-pressed={!history} onClick={() => { setPage(0); setHistory(false); }}>Chờ xử lý</button>
      <button aria-pressed={history} onClick={() => { setPage(0); setHistory(true); }}>Đã xử lý</button>
    </div> : <form className="moderation-filter" onSubmit={event => {
      event.preventDefault();
      setSearch(String(new FormData(event.currentTarget).get('search')).trim());
      setPage(0);
    }}>
      <select className="form-input" aria-label={community ? 'Trạng thái đề' : 'Trạng thái câu hỏi'} value={status} onChange={event => {
        setStatus(event.target.value as Receipt['status']);
        setPage(0);
      }}>
        {Object.entries(labels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <input name="search" type="search" maxLength={200} aria-label={community ? 'Tìm đề cộng đồng' : 'Tìm câu hỏi'} className="form-input"
        placeholder={community ? "Tìm theo tên đề…" : "Tìm chương hoặc câu hỏi…"} onChange={e => {
          if (!e.target.value) { setSearch(''); setPage(0); }
        }} />
      <button className="btn btn-primary"><Search size={16} /> Tìm</button>
    </form>}
    {history ? <QuizLoader admin={community} key={key} load={loadHistory}>{data =>
      <section className="card quiz-panel">
        <h2>Báo lỗi đã xử lý <span className="pill pill-blue">{data.total}</span></h2>
        {!data.items.length && <p>Chưa có báo lỗi nào đã xử lý.</p>}
        {data.items.map(item => <article key={item.id} className="moderation-recent">
          <div className="quiz-row">
            <small>{item.cohort} · {item.chapter} · {formatAttemptDate(item.resolvedAt)}</small>
            <span className="pill pill-success">{outcomes[item.resolution]}</span>
          </div>
          <strong>{item.prompt}</strong><p>{item.reason}</p>
        </article>)}
        {pagination(data.pages)}
      </section>}
    </QuizLoader> : <QuizLoader admin={community} key={key} load={load}>{data => <>
      <Queue cohortId={cohortId} data={data} reports={reports} status={status} onDone={() => {
        if (data.items.length === 1 && page > 0) setPage(page - 1);
        else refresh();
      }} />
      {pagination(data.pages)}
    </>}</QuizLoader>}
  </div>;
}

function Queue({ data, reports, status, cohortId, onDone }: {
  cohortId?: number;
  data: Page<Item>; reports: boolean; status: Receipt['status']; onDone: () => void;
}) {
  const [index, setIndex] = useState(0);
  const detail = useRef<HTMLDivElement>(null);
  const item = data.items[index];
  if (!item) return <section className="card quiz-panel bank-empty" role="status">
    {reports ? <Flag size={30} /> : <FileCheck2 size={30} />}
    <h2>{reports ? 'Không có câu hỏi nào đang chờ xử lý' : 'Không có nội dung phù hợp'}</h2>
    <p>{reports ? 'Khi người học gửi báo lỗi, bạn sẽ thấy phản hồi ở đây.'
      : 'Bạn có thể chọn trạng thái khác hoặc thay đổi từ khóa tìm kiếm.'}</p>
  </section>;

  return <div className="quiz-grid">
    <section className="card quiz-panel moderation-list">
      <h2>{reports ? 'Câu bị báo lỗi' : 'Danh sách gửi duyệt'} <span className="pill pill-blue">{data.total}</span></h2>
      <div className="moderation-options">
        {data.items.map((entry, i) => <button key={entry.id} className="quiz-item"
          aria-pressed={i === index} onClick={() => {
            setIndex(i);
            detail.current?.focus({ preventScroll: true });
            if (window.matchMedia('(max-width: 860px)').matches) detail.current?.scrollIntoView({ block: 'start' });
          }}>
          {cohortId === undefined && !reports ? <>
            <small>Đề cộng đồng · {entry.questions.length} câu</small>
            <strong>{entry.chapter}</strong>
          </> : <>
            <small>{entry.cohort} · {entry.chapter}</small>
            <strong>{entry.questions[0].prompt}</strong>
          </>}
          <small>{reports ? entry.reports.length + ' báo lỗi' : entry.author + ' · ' + formatAttemptDate(entry.submittedAt)}</small>
        </button>)}
      </div>
    </section>
    <div ref={detail} tabIndex={-1} className="moderation-detail">
      <ModerationDetail cohortId={cohortId} key={item.id} item={item} reports={reports}
        status={labels[status]} pending={status === 'PENDING'} onDone={onDone} />
    </div>
  </div>;
}
