import { useCallback, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { loadResult, type Result } from './attemptApi';
import { QuestionReview } from './QuestionReview';
import { formatAttemptDate, PlayLink } from './QuizLibrary';
import { QuizLoader } from './QuizLoader';
import { ReportQuestion } from './ReportQuestion';

export function ResultPage() {
  const { attemptId } = useParams();
  const load = useCallback((signal: AbortSignal) => loadResult(Number(attemptId), signal), [attemptId]);
  return <QuizLoader key={attemptId} load={load}>{data => <Review data={data} />}</QuizLoader>;
}

function Review({ data }: { data: Result }) {
  const { attempt, answers, questions } = data;
  const { quiz, correctCount, score } = attempt;
  const [index, setIndex] = useState(0);
  const skipped = answers.filter(value => value === -1).length;
  const state = (i: number) => answers[i] < 0 ? 'skipped'
    : answers[i] === questions[i].correctIndex ? 'correct' : 'wrong';
  const labels = { skipped: 'Bỏ trống', correct: 'Đúng', wrong: 'Sai' };
  return (
    <div className="quiz-page section-stack">
      <header className="page-header banner-check tint-sky">
        <div><h1 className="page-title">{quiz.title}</h1>
          <p className="page-subtitle">Kết quả · {formatAttemptDate(attempt.submittedAt)}</p>
        </div>
        <div className="quiz-actions">
          {quiz.community && <Link to="/question-bank?tab=community" className="btn btn-secondary btn-sm">Kho đề cộng đồng</Link>}
          {quiz.bankCohortId && <Link to={'/question-bank?cohortId=' + quiz.bankCohortId}
            className="btn btn-secondary btn-sm">Kho đề lớp</Link>}
          <Link to="/history" className="btn btn-secondary btn-sm">Lịch sử</Link>
          {attempt.canRetry && <PlayLink id={quiz.id} again />}
        </div>
      </header>
      {!attempt.canRetry && <p className="quiz-notice">Đề này đã thay đổi. Điểm và lời giải bên dưới được giữ theo lúc nộp bài.
        Hãy vào kho đề để chọn đề hiện có.</p>}
      <div className="quiz-grid">
        <section className="card quiz-panel practice-progress">
          <h2>Điểm của bạn</h2>
          <strong className="practice-score">{score.toLocaleString('vi-VN')}<small> / 10</small></strong>
          <div className="quiz-actions">
            <span className="pill pill-success">{correctCount} đúng</span>
            <span className="pill pill-danger">{questions.length - correctCount - skipped} sai</span>
            <span className="pill pill-neutral">{skipped} bỏ trống</span>
          </div>
          <h2>Xem lại từng câu</h2>
          <div className="practice-numbers">
            {questions.map((_, i) => (
              <button key={i} className={state(i)} aria-current={i === index ? 'step' : undefined}
                aria-label={'Câu ' + (i + 1) + ', ' + labels[state(i)]} onClick={() => setIndex(i)}>{i + 1}</button>
            ))}
          </div>
        </section>
        <div className="section-stack">
          <QuestionReview number={index + 1} question={questions[index]} selected={answers[index]} reference={!!quiz.bankCohortId || quiz.community} />
          {(quiz.bankCohortId || quiz.community) && <ReportQuestion cohortId={quiz.bankCohortId ?? null} quizId={quiz.id}
            index={index} state={data.questionStates[index]} />}
        </div>
      </div>
    </div>
  );
}
