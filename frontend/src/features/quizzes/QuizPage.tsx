import { aiPermission } from '../account/aiConsent';
import { QuotaBalance, refreshQuota } from './QuotaBalance';
import { PlayLink } from './QuizLibrary';
import { ContributionDialog } from '../cohorts/ContributionDialog';
import { BookOpen, ChevronLeft, ChevronRight, Save, Send, Sparkles } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ApiError } from '../../shared/api/httpClient';
import { ErrorAlert } from '../../shared/components/Alerts';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import { LoadingState } from '../../shared/components/States';
import { useToast } from '../../shared/components/ToastProvider';
import { getCourseDetail, listCourses } from '../courses/api/coursesApi';
import { LectureExitDialog } from '../courses/components/LectureExitDialog';
import type { CourseDetail, CourseSummary } from '../courses/types';
import { generate, getQuiz, getSource, listModels, listQuizzes, saveQuiz } from './quizApi';
import type { Model, Question, QuizSummary } from './quizApi';
import { QuestionReview } from './QuestionReview';

// Match QuizService.validate without modifying the text the student entered.
const comparisonKey = (text: string) => text.trim().replace(/\s+/gu, ' ').toLowerCase();

function reviewProblem(questions: Question[], offset = 0) {
  const prompts = new Map<string, number>();
  for (const [index, question] of questions.entries()) {
    const prompt = comparisonKey(question.prompt);
    const options = question.options.map(comparisonKey);
    const label = 'Câu ' + (index + offset + 1);
    if (!prompt || !question.explanation.trim() || options.includes('')) {
      return { index, message: label + ' cần đủ nội dung, bốn phương án và lời giải.' };
    }
    if (new Set(options).size !== 4) {
      return { index, message: label + ' có phương án trùng nhau. Hãy sửa trước khi lưu.' };
    }
    const previous = prompts.get(prompt);
    if (previous !== undefined) {
      return { index, message: label + ' trùng với câu ' + (previous + 1) + '. Hãy sửa hoặc bỏ một câu.' };
    }
    prompts.set(prompt, index);
  }
}

function parts(text: string, limit: number) {
  const result: string[] = [];
  let from = 0;
  while (from < text.length) {
    let end = Math.min(from + limit, text.length);
    if (end < text.length) {
      const sentence = text.lastIndexOf('. ', end - 1);
      const space = text.lastIndexOf(' ', end);
      if (sentence > end - 800) end = sentence + 1;
      else if (space > end - 200) end = space;
      else if (/[\uD800-\uDBFF]/.test(text[end - 1])) end--;
    }
    const part = text.slice(from, end).trim();
    if (part) result.push(part);
    from = end;
  }
  return result;
}

const message = (err: unknown) => err instanceof ApiError ? err.message : 'Chưa kết nối được máy chủ. Vui lòng thử lại.';

export function QuizPage() {
  const [params] = useSearchParams();
  const notify = useToast();
  const [courses, setCourses] = useState<CourseSummary[]>([]);
  const [courseId, setCourseId] = useState(Number(params.get('courseId')) || 0);
  const [detail, setDetail] = useState<CourseDetail>();
  const [chapterId, setChapterId] = useState(Number(params.get('chapterId')) || 0);
  const [models, setModels] = useState<Model[]>([]);
  const [modelId, setModelId] = useState('');
  const [text, setText] = useState('');
  const [part, setPart] = useState(0);
  const [count, setCount] = useState(5);
  const [saved, setSaved] = useState<QuizSummary[]>([]);
  const [opened, setOpened] = useState<QuizSummary>();
  const [questions, setQuestions] = useState<Question[]>([]);
  const [index, setIndex] = useState(0);
  const [title, setTitle] = useState('');
  const [confirm, setConfirm] = useState<'remove' | 'discard'>();
  const [contributing, setContributing] = useState(false);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [sourceError, setSourceError] = useState('');
  const [retry, setRetry] = useState(0);
  const [failed, setFailed] = useState(false);

  const chapter = detail?.chapters.find(item => item.id === chapterId);
  const model = models.find(item => item.id === modelId);
  const chunks = useMemo(() => parts(text, model?.maxChars ?? 24000), [text, model]);
  const source = chunks[part] ?? '';
  const reviewing = questions.length > 0;
  const visibleError = error || (!reviewing && sourceError);
  const editing = reviewing && !opened;

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    async function load() {
      setLoading(true);
      setError('');
      try {
        const [options, subjects, library] = await Promise.all([listModels(signal), listCourses(signal), listQuizzes(signal)]);
        if (signal.aborted) return;
        setModels(options);
        setModelId(previous => options.some(m => m.available && m.id === previous)
          ? previous : options.find(m => m.available && !m.id.startsWith('grok-'))?.id ?? '');
        setCourses(subjects);
        setSaved(library);
        setCourseId(prev => subjects.find(item => item.id === prev)?.id ?? subjects[0]?.id ?? 0);
      } catch (err) {
        if (!signal.aborted) setError(message(err));
      } finally {
        if (!signal.aborted) setLoading(false);
      }
    }
    void load();
    return () => controller.abort();
  }, [retry]);

  useEffect(() => {
    if (!courseId || loading || !courses.some(c => c.id === courseId)) return;
    const controller = new AbortController();
    getCourseDetail(courseId, controller.signal).then(item => {
      if (controller.signal.aborted) return;
      setDetail(item);
      setChapterId(prev => prev
        ? item.chapters.find(c => c.id === prev && c.hasLecture)?.id ?? 0
        : item.chapters.find(c => c.hasLecture)?.id ?? 0);
    }).catch(err => { if (!controller.signal.aborted) setError(message(err)); });
    return () => controller.abort();
  }, [courseId, loading, courses]);

  useEffect(() => {
    setText('');
    setSourceError('');
    setPart(0);
    if (!chapter || loading) return;
    const controller = new AbortController();
    getSource({ courseId, chapterId }, controller.signal).then(data => {
      if (!controller.signal.aborted) setText(data.text || ' ');
    }).catch(err => { if (!controller.signal.aborted) setSourceError(message(err)); });
    return () => controller.abort();
  }, [chapter, chapterId, courseId, loading]);

  async function create() {
    if (!model || !source || busy) return;
    setBusy(true);
    setError('');
    try {
      const permission = await aiPermission(model.id);
      if (!permission) return;
      const result = await generate({ ...permission, courseId, chapterId, source, model: model.id, count });
      setTitle(('Ôn tập · ' + chapter?.name).slice(0, 180));
      setQuestions(result.questions);
      setIndex(0);
      setFailed(false);
    } catch (err) {
      // Reload changed material for review before sending another AI request.
      const stale = err instanceof ApiError && err.code === 'SOURCE_CHANGED';
      if (stale) {
        setText('');
        setSourceError(message(err));
      } else {
        setError(message(err));
      }
      setFailed(!stale);
    } finally { setBusy(false); refreshQuota(); }
  }

  async function save() {
    if (busy) return false;
    if (!title.trim()) { setError('Hãy đặt tên bộ đề.'); return false; }
    const problem = reviewProblem(questions);
    if (problem) {
      setIndex(problem.index);
      setError(problem.message);
      return false;
    }
    setBusy(true);
    setError('');
    try {
      const quiz = await saveQuiz({ courseId, chapterId }, title.trim(), questions);
      setSaved(prev => [quiz, ...prev]);
      setOpened(quiz);
      setIndex(0);
      notify('Đã lưu bộ đề cá nhân.');
      return true;
    } catch (err) {
      setError(message(err));
      return false;
    } finally { setBusy(false); }
  }

  async function openQuiz(id: number) {
    setBusy(true);
    setError('');
    try {
      const result = await getQuiz(id);
      setOpened(result.quiz);
      setQuestions(result.questions);
      setIndex(0);
    } catch (err) { setError(message(err)); }
    finally { setBusy(false); }
  }

  function reset() {
    setOpened(undefined);
    setQuestions([]);
    setError('');
    setIndex(0);
  }

  if (loading) return <LoadingState label="Đang tải môn học và bộ đề..." />;
  return (
    <div className="quiz-page section-stack">
      <header className="page-header banner-mascot tint-sky">
        <div>
          <h1 className="page-title">{opened?.title ?? (editing ? 'Duyệt câu hỏi' : 'Tạo đề bằng AI')}</h1>
          <p className="page-subtitle">{opened ? opened.sourceName + ' · Đề cá nhân'
            : editing ? 'Kiểm tra đáp án và đối chiếu trích dẫn trước khi lưu. AI có thể trả lời sai.'
            : 'Chọn bài giảng, tạo câu hỏi và lưu bộ đề của riêng bạn.'}</p>
          {!opened && <QuotaBalance />}
        </div>
        {opened && <div className="quiz-actions">
          <Link className="btn btn-secondary btn-sm" to="/question-bank">Kho đề cá nhân</Link>
          <PlayLink id={opened.id} />
        </div>}
        {reviewing && <button className="btn btn-secondary" disabled={busy}
          onClick={() => editing ? setConfirm('discard') : reset()}>{editing ? 'Bỏ bản nháp' : 'Về danh sách'}</button>}
      </header>
      {visibleError && <ErrorAlert message={visibleError} action={!reviewing && !failed
        ? <button className="btn btn-secondary btn-sm" disabled={busy} onClick={() => setRetry(retry + 1)}>Tải lại</button> : undefined} />}
      {!reviewing ? (
        <div className="quiz-grid">
          <section className="card quiz-panel">
            <h2><BookOpen size={20} /> Nguồn câu hỏi</h2>
            {!courses.length ? <Link to="/courses">Thêm môn học và bài giảng để bắt đầu</Link> : (
              <fieldset disabled={busy} className="quiz-fields">
                <label className="form-field"><span className="form-label">Môn học</span>
                  <select className="form-input" value={courseId} onChange={e => {
                    setDetail(undefined); setText(''); setChapterId(0); setError(''); setFailed(false); setCourseId(+e.target.value);
                  }}>{courses.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select>
                </label>
                <label className="form-field"><span className="form-label">Buổi học và bài giảng</span>
                  <select className="form-input" value={chapterId} onChange={e => {
                    setChapterId(+e.target.value); setText(''); setError(''); setFailed(false);
                  }}>
                    <option value={0} disabled>{detail ? 'Chọn bài giảng có nội dung' : 'Đang tải bài học…'}</option>
                    {detail?.sessions.map(group => <optgroup key={group.id} label={group.name}>
                      {detail.chapters.filter(c => c.sessionId === group.id).map(c =>
                        <option value={c.id} disabled={!c.hasLecture} key={c.id}>{c.name}{!c.hasLecture && ' · Chưa có nội dung'}</option>)}
                    </optgroup>)}
                  </select>
                </label>
                {detail && !chapter && <Link to={'/courses/' + courseId}>Bổ sung nội dung bài giảng</Link>}
                <label className="form-field"><span className="form-label">Mô hình AI</span>
                  <select className="form-input" value={modelId} onChange={e => {
                    setPart(0); setModelId(e.target.value);
                    if (failed) { setError(''); setFailed(false); }
                  }}>
                    {!model && <option value="">{models.some(m => m.available) ? 'Chọn mô hình AI' : 'Chưa kết nối AI'}</option>}
                    {models.map(m => <option disabled={!m.available} key={m.id} value={m.id}>{m.label}{!m.available && ' · Chưa bật'}</option>)}
                  </select>
                </label>
                {!models.some(m => m.available) && <p className="quiz-notice">Quản trị viên cần kết nối Gemini, Groq hoặc Grok trước khi tạo đề. Bạn vẫn có thể mở đề đã lưu.</p>}
                {chapter && !text && !visibleError && <span>Đang tải văn bản…</span>}
                {chapter && text && !source && <p>Hãy thêm văn bản vào bài. AI chưa đọc nội dung trong ảnh.</p>}
                {chunks.length > 1 && <label className="form-field"><span className="form-label">Phần bài giảng dùng tạo đề</span>
                  <select className="form-input" value={part} onChange={e => setPart(+e.target.value)}>
                    {chunks.map((chunk, i) => <option key={i} value={i}>Phần {i + 1} · {chunk.slice(0, 42)}…</option>)}
                  </select>
                </label>}
                {source && <details className="quiz-source"><summary>Xem văn bản gửi AI · {source.length.toLocaleString('vi-VN')} ký tự</summary>
                  <p>{source}</p></details>}
                <div className="quiz-row"><strong>Số câu hỏi</strong><div className="quiz-actions">
                  {[5, 10].map(n => <button key={n} aria-pressed={count === n}
                    className={count === n ? 'btn btn-primary btn-sm' : 'btn btn-secondary btn-sm'}
                    onClick={() => setCount(n)}>{n} câu</button>)}
                </div></div>
                {model?.id.startsWith('grok-') && <p className="quiz-notice">Grok sử dụng API tính phí của xAI. Mỗi lần tạo hoặc thử lại có thể phát sinh phí.</p>}
                {model && <small>Khi bấm tạo, văn bản đã chọn sẽ được gửi tới {model.label}. Không gửi thông tin cá nhân hoặc tài liệu mật.</small>}
                <button className="btn btn-ai" disabled={!model || !source || busy} onClick={() => void create()}>
                  <Sparkles size={18} /> {busy ? 'Đang xử lý…' : failed ? 'Thử lại' : 'Tạo ' + count + ' câu hỏi'}
                </button>
              </fieldset>
            )}
          </section>
          <section className="card quiz-panel">
            <h2>Đề cá nhân <span className="pill pill-blue">{saved.length}</span></h2>
            {!saved.length && <p>Đề bạn đã duyệt và lưu sẽ xuất hiện ở đây. Chỉ bạn xem được các đề này.</p>}
            {saved.map(item => <div key={item.id} className="quiz-item practice-row">
              <span><strong>{item.title}</strong><small>{item.count} câu · {new Date(item.createdAt).toLocaleDateString('vi-VN')}</small></span>
              <div className="quiz-actions">
                <button className="btn btn-secondary btn-sm" disabled={busy} onClick={() => void openQuiz(item.id)}>Xem đề</button>
                {!busy && <PlayLink id={item.id} />}
              </div>
            </div>)}
          </section>
        </div>
      ) : (
        <div className="quiz-grid">
          <section className="card quiz-panel">
            {editing && <label className="form-field"><span className="form-label">Tên bộ đề</span>
              <input className="form-input" maxLength={180} value={title} disabled={busy}
                onChange={e => { setTitle(e.target.value); setError(''); }} />
            </label>}
            <h2>Câu hỏi · {questions.length}</h2>
            <div className="quiz-actions">{questions.map((_, i) =>
              <button key={i} aria-label={'Câu ' + (i + 1)} aria-pressed={i === index} disabled={busy}
                className={i === index ? 'btn btn-primary btn-sm' : 'btn btn-secondary btn-sm'}
                onClick={() => setIndex(i)}>{i + 1}</button>)}</div>
            {editing && <button className="btn btn-primary" disabled={busy} onClick={() => void save()}>
              <Save size={16} /> {busy ? 'Đang lưu…' : 'Lưu đề cá nhân'}
            </button>}
            {editing && <button className="btn btn-secondary" disabled={busy}
              onClick={() => {
                const problem = reviewProblem([questions[index]], index);
                if (problem) setError(problem.message);
                else { setError(''); setContributing(true); }
              }}>
              <Send size={16} /> Đóng góp câu {index + 1} cho lớp
            </button>}
          </section>
          <fieldset className="quiz-fields" disabled={busy}>
            <QuestionReview question={questions[index]} number={index + 1} sourceName={opened?.sourceName ?? chapter?.name}
              onEdit={editing ? q => {
                setError('');
                setQuestions(prev => prev.map((item, i) => index === i ? q : item));
              } : undefined}
              onRemove={editing && questions.length > 1 ? () => setConfirm('remove') : undefined} />
            {questions.length > 1 && <div className="quiz-row">
              <button className="btn btn-secondary btn-sm" disabled={index === 0} onClick={() => setIndex(index - 1)}>
                <ChevronLeft size={16} /> Câu trước
              </button>
              <span role="status">{index + 1} / {questions.length}</span>
              <button className="btn btn-secondary btn-sm" disabled={index === questions.length - 1}
                onClick={() => setIndex(index + 1)}>Câu sau <ChevronRight size={16} /></button>
            </div>}
          </fieldset>
        </div>
      )}
      {confirm && <ConfirmDialog title={confirm === 'discard' ? 'Bỏ bản nháp?' : 'Bỏ câu ' + (index + 1) + '?'}
        description={confirm === 'discard' ? 'Thao tác này không thể hoàn tác.'
          : <>“{questions[index].prompt}”<br />Sau khi bỏ, bộ đề còn {questions.length - 1} câu.</>}
        confirmLabel={confirm === 'discard' ? 'Bỏ bản nháp' : 'Bỏ câu'}
        onClose={() => setConfirm(undefined)}
        onConfirm={async () => {
          if (confirm === 'discard') reset();
          else {
            setError('');
            setQuestions(questions.filter((_, i) => index !== i));
            setIndex(Math.min(index, questions.length - 2));
          }
        }} />}
      {editing && contributing && <ContributionDialog
        draft={{ question: questions[index], number: index + 1, chapter: chapter?.name ?? '', lecture: { courseId, chapterId } }}
        onClose={() => setContributing(false)} onSent={() => setContributing(false)} />}
      <LectureExitDialog title="Lưu bộ đề trước khi rời trang?" dirty={editing} canSave={!busy} saving={busy} onSave={save} />
    </div>
  );
}
