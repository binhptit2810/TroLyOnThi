import { Globe, History, Play, Sparkles } from 'lucide-react';
import { useEffect, useState } from 'react';
import { CommunityDialog, statusLabels } from './CommunityBank';
import { submissions, type Submission } from './communityApi';
import { Link } from 'react-router-dom';
import { ErrorAlert } from '../../shared/components/Alerts';
import { listQuizzes, type QuizSummary } from './quizApi';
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
  const [share, setShare] = useState<QuizSummary>();
  const [sent, setSent] = useState<Map<number, Submission['status']>>();
  const [statusError, setStatusError] = useState(false);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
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
        <Link className="btn btn-ai" to="/create-quiz"><Sparkles size={16} />Tạo đề AI</Link>
      </header>
      <div className="quiz-actions">
        <Link to="/history" className="btn btn-secondary btn-sm"><History size={16} /> Lịch sử làm bài</Link>
        <Link to="/question-bank?tab=classes" className="btn btn-secondary btn-sm">Kho đề lớp</Link>
        <Link to="/question-bank?tab=community" className="btn btn-secondary btn-sm"><Globe size={16} /> Kho đề cộng đồng</Link>
      </div>
      {statusError && <ErrorAlert message="Chưa tải được trạng thái chia sẻ. Bạn vẫn có thể làm đề cá nhân."
        action={<button className="btn btn-secondary btn-sm" onClick={() => setRetry(v => v + 1)}>Thử lại</button>} />}
      <QuizLoader load={listQuizzes}>{(quizzes: QuizSummary[]) =>
        <section className="card quiz-panel">
          <h2>Đề đã lưu <span className="pill pill-blue">{quizzes.length}</span></h2>
          {!quizzes.length && <p>Bạn chưa có đề nào. Hãy tạo và lưu đề từ một bài giảng để bắt đầu.</p>}
          {quizzes.map(quiz => {
            const status = sent?.get(quiz.id);
            return <div key={quiz.id} className="quiz-item practice-row">
              <span><strong>{quiz.title}</strong>
                <small>{quiz.sourceName} · {quiz.count} câu · {new Date(quiz.createdAt).toLocaleDateString('vi-VN')}</small>
              </span>
              <div className="quiz-actions">
                {status ? <Link className="btn btn-secondary btn-sm" to="/question-bank?tab=community&mine=1">
                  {statusLabels[status]} · Cộng đồng
                </Link> : <button className="btn btn-secondary btn-sm" disabled={!sent} onClick={() => setShare(quiz)}>
                  <Globe size={15} /> {!sent && !statusError ? 'Đang kiểm tra…' : 'Gửi lên cộng đồng'}
                </button>}
                <PlayLink id={quiz.id} />
              </div>
            </div>;
          })}
        </section>
      }</QuizLoader>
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
