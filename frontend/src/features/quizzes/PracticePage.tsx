import { ArrowLeft, ArrowRight, Check, Send } from 'lucide-react';
import { useCallback, useEffect, useRef, useState, type RefObject } from 'react';
import { Link, useBeforeUnload, useBlocker, useNavigate, useOutletContext, useParams } from 'react-router-dom';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import { loadPractice, submitPractice, type Practice } from './attemptApi';
import { QuizLoader } from './QuizLoader';
import { ReportQuestion } from './ReportQuestion';

export function PracticePage() {
  const { quizId } = useParams();
  const load = useCallback((signal: AbortSignal) => loadPractice(Number(quizId), signal), [quizId]);
  return <QuizLoader key={quizId} load={load}>{data => <PracticeForm data={data} />}</QuizLoader>;
}

function PracticeForm({ data }: { data: Practice }) {
  const { quiz, questions } = data;
  const [index, setIndex] = useState(0);
  const [answers, setAnswers] = useState<number[]>(() => questions.map(() => -1));
  const [confirm, setConfirm] = useState(false);
  const [logout, setLogout] = useState<(() => void) | null>(null);
  const { beforeLogout } = useOutletContext<{ beforeLogout: RefObject<((proceed: () => void) => void) | null> }>();
  const navigate = useNavigate();
  const submitted = useRef(false);
  const answered = answers.filter(a => a >= 0).length;
  const remaining = questions.length - answered;
  const question = questions[index];
  const blocker = useBlocker(() => answered > 0 && !submitted.current);
  useBeforeUnload(useCallback(event => {
    if (answered && !submitted.current) {
      event.preventDefault();
      event.returnValue = true;
    }
  }, [answered]));
  useEffect(() => {
    beforeLogout.current = answered ? proceed => setLogout(() => proceed) : null;
    return () => { beforeLogout.current = null; };
  }, [answered, beforeLogout]);

  function choose(answer: number) {
    setAnswers(prev => prev.map((value, i) => i === index ? answer : value));
  }

  return (
    <div className="quiz-page section-stack">
      <header className="page-header banner-book tint-sky">
        <div><h1 className="page-title">{quiz.title}</h1>
          <p className="page-subtitle">{quiz.sourceName} · {quiz.count} câu trắc nghiệm</p>
        </div>
        <Link to={quiz.community ? '/question-bank?tab=community' :
          quiz.bankCohortId ? '/question-bank?cohortId=' + quiz.bankCohortId : '/question-bank'}
          className="btn btn-secondary btn-sm">Về kho đề</Link>
      </header>
      <div className="practice-layout">
        <section className="card quiz-panel practice-main">
          <div className="quiz-row">
            <span className="pill pill-blue" aria-live="polite">Câu {index + 1} / {questions.length}</span>
            <button className="btn btn-secondary btn-sm" disabled={answers[index] < 0}
              onClick={() => choose(-1)}>Bỏ chọn</button>
          </div>
          <fieldset className="quiz-fields">
            <legend>{question.prompt}</legend>
            {question.options.map((option, i) => (
              <label className={'practice-option' + (answers[index] === i ? ' selected' : '')} key={i}>
                <input type="radio" name="answer" checked={answers[index] === i} onChange={() => choose(i)} />
                <b>{'ABCD'[i]}</b>
                <span>{option}</span>
                {answers[index] === i && <Check size={18} aria-hidden="true" />}
              </label>
            ))}
          </fieldset>
          {(quiz.bankCohortId || quiz.community) && <ReportQuestion cohortId={quiz.bankCohortId ?? null} quizId={quiz.id}
            index={index} state={data.questionStates[index]} />}
          <div className="quiz-row">
            <button className="btn btn-secondary btn-sm" disabled={!index} onClick={() => setIndex(index - 1)}>
              <ArrowLeft size={16} /> Câu trước
            </button>
            {index < questions.length - 1 ? (
              <button className="btn btn-primary btn-sm" onClick={() => setIndex(index + 1)}>Câu tiếp <ArrowRight size={16} /></button>
            ) : remaining > 0 ? (
              <button className="btn btn-secondary btn-sm" onClick={() => setIndex(answers.indexOf(-1))}>Câu chưa làm</button>
            ) : null}
          </div>
        </section>
        <aside className="card quiz-panel practice-progress">
          <h2>Tiến độ</h2>
          <div>
            <div className="quiz-row"><strong>{answered}/{questions.length} đã chọn</strong><small>Còn {remaining} câu</small></div>
            <progress value={answered} max={questions.length} aria-label="Số câu đã chọn" />
          </div>
          <div className="practice-numbers">
            {answers.map((answer, i) => (
              <button key={i} aria-label={'Câu ' + (i + 1) + (answer < 0 ? ', chưa trả lời' : ', đã trả lời')}
                aria-current={i === index ? 'step' : undefined} className={answer >= 0 ? 'answered' : ''}
                onClick={() => setIndex(i)}>{i + 1}</button>
            ))}
          </div>
          <button className="btn btn-primary" onClick={() => setConfirm(true)}><Send size={16} /> Nộp bài</button>
        </aside>
      </div>
      {confirm && <ConfirmDialog title="Nộp bài để xem điểm?" danger={false} confirmLabel="Nộp bài"
        description={remaining ? 'Còn ' + remaining + ' câu chưa chọn. Các câu bỏ trống sẽ không được tính điểm.'
          : 'Bạn đã trả lời đủ ' + questions.length + ' câu. Kết quả sẽ được lưu vào lịch sử.'}
        onClose={() => setConfirm(false)}
        onConfirm={async () => {
          const attempt = await submitPractice(data, answers);
          if (answered) window.dispatchEvent(new Event('study-completed'));
          submitted.current = true;
          navigate('/history/' + attempt.id, { replace: true });
        }} />}
      {(logout || blocker.state === 'blocked') && <ConfirmDialog title="Rời bài đang làm?"
        description="Các lựa chọn chưa nộp sẽ bị mất. Bạn vẫn có thể làm lại đề từ đầu."
        confirmLabel="Rời bài" onClose={() => { setLogout(null); blocker.reset?.(); }}
        onConfirm={async () => {
          submitted.current = true;
          if (logout) logout();
          else blocker.proceed?.();
        }} />}
    </div>
  );
}
