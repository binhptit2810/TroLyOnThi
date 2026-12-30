import { History, Play, Sparkles } from 'lucide-react';
import { Link } from 'react-router-dom';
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
      </div>
      <QuizLoader load={listQuizzes}>{(quizzes: QuizSummary[]) =>
        <section className="card quiz-panel">
          <h2>Đề đã lưu <span className="pill pill-blue">{quizzes.length}</span></h2>
          {!quizzes.length && <p>Bạn chưa có đề nào. Hãy tạo và lưu đề từ một bài giảng để bắt đầu.</p>}
          {quizzes.map(quiz => (
            <div key={quiz.id} className="quiz-item practice-row">
              <span><strong>{quiz.title}</strong>
                <small>{quiz.sourceName} · {quiz.count} câu · {new Date(quiz.createdAt).toLocaleDateString('vi-VN')}</small>
              </span>
              <PlayLink id={quiz.id} />
            </div>
          ))}
        </section>
      }</QuizLoader>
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
                <small>{item.quiz.bankCohortId && item.quiz.sourceName + ' · '}
                  {formatAttemptDate(item.submittedAt)} · Đúng {item.correctCount}/{item.quiz.count} câu</small>
              </span>
              <div className="quiz-actions">
                <strong className="pill pill-blue">{item.score.toLocaleString('vi-VN')}/10</strong>
                <Link className="btn btn-secondary btn-sm" to={'/history/' + item.id}>Xem kết quả</Link>
                {item.canRetry ? <PlayLink id={item.quiz.id} again /> :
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
