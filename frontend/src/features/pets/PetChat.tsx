import { aiPermission } from '../account/aiConsent';
import { QuotaBalance, refreshQuota } from '../quizzes/QuotaBalance';
import { ArrowUpRight, BookOpen, ChevronRight, Minus, Send, Settings, Trash2, X } from 'lucide-react';
import { useEffect, useLayoutEffect, useRef, useState, type CSSProperties } from 'react';
import { Link, useMatch } from 'react-router-dom';
import { ApiError } from '../../shared/api/httpClient';
import { listModels, type Model } from '../quizzes/quizApi';
import { useStudyStreak } from '../progress/useStudyStreak';
import { ask, type Pet, type StudyCourse, type Turn } from './petApi';
import { PetArt } from './PetArt';
import { TutorAnswer } from './TutorAnswer';

interface Props {
  pet: Pet;
  open: boolean;
  style: CSSProperties;
  edit: () => void;
  close: () => void;
  thinking: (value: boolean) => void;
}

const starters = [
  ['Giải thích', 'Giải thích dễ hiểu và cho mình một ví dụ về '],
  ['Gợi ý', 'Chỉ gợi ý bước tiếp theo, đừng đưa đáp án. Đề bài của mình là '],
  ['Tự kiểm tra', 'Hỏi mình một câu, chờ mình trả lời rồi nhận xét. Chủ đề là '],
];
const lessonStarters = [
  ['Tóm tắt bài', 'Tóm tắt bài học này thành các ý ngắn để mình ôn thi.'],
  ['Giải thích', 'Giải thích ý chính của bài này bằng một ví dụ dễ hiểu.'],
  ['Tự kiểm tra', 'Dựa trên bài này, hỏi mình một câu trắc nghiệm. Đợi mình trả lời rồi giải thích.'],
];
const followUps = [
  ['Dễ hiểu hơn', 'Giải thích lại đơn giản hơn bằng một ví dụ khác nhé.'],
  ['Gợi ý', 'Cho mình một gợi ý nhỏ, chưa cần đáp án.'],
  ['Hỏi mình', 'Hỏi mình một câu để kiểm tra phần vừa học và chờ mình trả lời.'],
];
const coursePrompts = [
  ['Tóm tắt môn', 'Tóm tắt các ý chính theo từng bài đã lưu trong môn này.'],
  ['Lên lịch ôn', 'Lập kế hoạch ôn môn này trong 3 ngày dựa trên các bài mình đã có.'],
  ['Hỏi mình', 'Dựa vào nội dung các bài đã lưu, hỏi mình một câu và chờ mình trả lời.'],
];
const catalogPrompts = [
  ['Lên lịch ôn', 'Lập kế hoạch ôn các môn của mình trong 7 ngày, mỗi ngày 30 phút.'],
];

export function PetChat({ pet, open, style, edit, close, thinking }: Props) {
  const lecture = useMatch('/courses/:courseId/chapters/:chapterId/lecture');
  const [attach, setAttach] = useState(false);
  const [course, setCourse] = useState<StudyCourse | null>(null);
  const [models, setModels] = useState<Model[]>([]);
  const [model, setModel] = useState('');
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(false);
  const [retry, setRetry] = useState(0);
  const [turns, setTurns] = useState<Turn[]>([]);
  const [question, setQuestion] = useState('');
  const [pending, setPending] = useState('');
  const [error, setError] = useState('');
  const { streak } = useStudyStreak(open);
  const input = useRef<HTMLTextAreaElement>(null);
  const log = useRef<HTMLDivElement>(null);
  const latest = useRef<HTMLParagraphElement>(null);
  const links = turns.at(-1)?.links;
  const prompts = links?.length
    ? course ? coursePrompts : catalogPrompts
    : turns.length ? followUps : attach ? lessonStarters : starters;
  const request = useRef<AbortController | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setLoadError(false);
    listModels(controller.signal).then(items => {
      const available = items.filter(m => m.available);
      setModels(available);
      setModel(available.find(m => !m.id.startsWith('grok-'))?.id ?? '');
    }).catch(() => {
      if (!controller.signal.aborted) setLoadError(true);
    }).finally(() => {
      if (!controller.signal.aborted) setLoading(false);
    });
    return () => controller.abort();
  }, [retry]);

  useEffect(() => {
    if (open) input.current?.focus();
  }, [open]);

  useEffect(() => () => {
    request.current?.abort();
    thinking(false);
  }, [thinking]);

  useLayoutEffect(() => {
    const box = log.current;
    if (!open || !box) return;
    // Long explanations should start at the first step, not the final line.
    if (latest.current && !pending && !error) {
      box.scrollTop += latest.current.getBoundingClientRect().top - box.getBoundingClientRect().top - 8;
    } else if (!error) {
      box.scrollTop = pending ? box.scrollHeight : 0;
    }
  }, [turns, pending, open, error]);

  function clear() {
    setCourse(null);
    setAttach(false);
    setTurns([]);
    setError('');
    setQuestion('');
  }

  // A picker action is a local lookup only. The next question uses the confirmed course ID.
  async function send(pick?: StudyCourse | null) {
    const lookup = pick !== undefined;
    const text = lookup ? pick ? 'Xem các bài trong môn này' : 'Môn của mình' : question.trim();
    if (!text || request.current) return;
    const controller = new AbortController();
    request.current = controller;
    setError('');
    const displayText = pick ? 'Ôn môn ' + pick.name : text;
    setPending(displayText);
    if (!lookup) setQuestion('');
    thinking(true);
    try {
      const active = lookup ? pick : course;
      const source = active ? { studyCourseId: active.id } : !lookup && attach && lecture ? {
        courseId: Number(lecture.params.courseId), chapterId: Number(lecture.params.chapterId),
      } : undefined;
      const selected = lookup ? 'local' : model || 'local';
      const permission = await aiPermission(selected, controller.signal);
      if (!permission) {
        if (!controller.signal.aborted) setQuestion(text);
        return;
      }
      const reply = await ask(selected, text, lookup ? [] : turns, controller.signal, source, permission.consentVersion);
      if (controller.signal.aborted) return;
      const next = reply.studyCourse ?? null;
      const changed = lookup || next?.id !== course?.id;
      setCourse(next);
      if (next || lookup) setAttach(false);
      setTurns(previous => [...(changed ? [] : previous.slice(-19)), { question: displayText, ...reply }]);
      if (changed) input.current?.focus();
    } catch (err) {
      if (controller.signal.aborted) return;
      if (!lookup) setQuestion(text);
      setError(err instanceof ApiError ? err.message : 'Không nhận được trả lời. Vui lòng thử lại.');
    } finally {
      if (!lookup) refreshQuota();
      if (!controller.signal.aborted) {
        request.current = null;
        setPending('');
        thinking(false);
      }
    }
  }

  return <section hidden={!open} className="pet-chat" role="dialog" aria-label={'Trò chuyện với ' + pet.name}
    style={style} onKeyDown={e => { if (e.key === 'Escape') { e.stopPropagation(); close(); } }}>
    <header className="pet-line">
      <PetArt pet={pet} />
      <div><strong>{pet.name}</strong><small>{streak ? 'Chuỗi ' + streak.current + ' ngày · Kỷ lục ' + streak.best : 'Bạn đồng hành AI'}</small></div>
      <button title="Xóa hội thoại" aria-label="Xóa hội thoại" disabled={!!pending} onClick={clear}><Trash2 size={17} /></button>
      <button title="Tùy chỉnh" aria-label="Tùy chỉnh bạn đồng hành" onClick={edit}><Settings size={18} /></button>
      <button title="Thu nhỏ" aria-label="Thu nhỏ" onClick={close}><Minus size={20} /></button>
    </header>
    {course && <div className="pet-study-active">
      <BookOpen size={17} aria-hidden="true" />
      <strong title={course.name}>{course.name}</strong>
      <button type="button" disabled={!!pending} onClick={() => void send(null)}>Đổi môn</button>
      <button type="button" aria-label="Bỏ chọn môn" title="Bỏ chọn môn" disabled={!!pending} onClick={clear}>
        <X size={17} />
      </button>
    </div>}
    <div className="pet-log" ref={log} role="log" aria-live="polite">
      {!course && <p>{attach ? 'Bạn muốn ôn phần nào của bài đã lưu? Mình có thể tóm tắt hoặc hỏi từng câu để bạn luyện tập.'
        : 'Chào bạn, mình là ' + pet.name + '! Bạn có thể chọn môn để ôn theo bài đã lưu hoặc gửi câu hỏi ngay nhé.'}</p>}
      {turns.map(({ question: q, answer, links, studyCourse }, index) => <div key={index}>
        <p className="pet-mine">{q}</p>
        <p ref={index === turns.length - 1 ? latest : undefined}><TutorAnswer text={answer} /></p>
        {!!links?.length && (studyCourse ? <details className="pet-outline">
          <summary>Xem buổi và bài học</summary>
          <ol className="pet-study-links">
            {links.map(({ courseId, chapterId, title, detail }, position) => <li key={position}>
              <Link to={chapterId ? `/courses/${courseId}/chapters/${chapterId}/lecture` : `/courses/${courseId}`}>
                <span>{position + 1}</span>
                <div><strong>{title}</strong><small>{detail}</small></div>
                <ArrowUpRight size={16} aria-hidden="true" />
              </Link>
            </li>)}
          </ol>
        </details> : <ol className="pet-study-links">
          {links.map(({ courseId, title, detail }, position) => <li key={courseId}>
            <button type="button" disabled={!!pending} onClick={() => void send({ id: courseId, name: title })}>
              <span>{position + 1}</span>
              <span><strong>{title}</strong><small>{detail}</small></span>
              <ChevronRight size={16} aria-hidden="true" />
            </button>
          </li>)}
        </ol>)}
      </div>)}
      {pending && <><p className="pet-mine">{pending}</p><p>Đang suy nghĩ…</p></>}
      {!pending && !question && <div className="pet-prompts" role="group" aria-label="Gợi ý câu hỏi">
        {!course && !links?.length && <button type="button" onClick={() => void send(null)}>Môn của mình</button>}
        {model && prompts.map(([label, text]) => <button type="button" key={label} onClick={() => {
          setQuestion(text);
          input.current?.focus();
        }}>{label}</button>)}
      </div>}
    </div>
    <form onSubmit={event => { event.preventDefault(); void send(); }}>
      {loading ? <small>Đang tải mô hình…</small> : loadError || !models.length ?
        <div className="pet-line"><small>{loadError ? 'Chưa tải được mô hình.' : 'Chưa có mô hình AI khả dụng.'}</small>
          <button type="button" className="btn btn-secondary btn-sm" onClick={() => setRetry(v => v + 1)}>Thử lại</button>
        </div> : <>
        {open && <QuotaBalance />}
        <select aria-label="Mô hình AI" value={model} disabled={!!pending}
          onChange={e => { setModel(e.target.value); clear(); }}>
          {!model && <option value="">Chọn mô hình AI</option>}
          {models.map(m => <option key={m.id} value={m.id}>{m.label}</option>)}
        </select>
        {model.startsWith('grok-') && <small>Grok có thể tính phí cho mỗi tin nhắn gửi đi.</small>}
        {lecture && !course && <label className="pet-check"><input type="checkbox" checked={attach} disabled={!!pending}
          onChange={e => { setAttach(e.target.checked); setTurns([]); setError(''); }} />
          Gửi đoạn liên quan trong bài đã lưu (tối đa 5.000 ký tự)</label>}
        <small>{course ? 'Mỗi câu hỏi gửi AI tối đa 5.000 ký tự từ các bài đã lưu và 3 lượt chat trước. Đổi hoặc bỏ môn sẽ xóa chat.'
          : 'AI có thể nhận tên môn, buổi, bài liên quan' + (attach ? ', trích đoạn đã chọn' : '') + ' và 3 lượt chat gần nhất. Đổi trang, nguồn hoặc mô hình sẽ xóa chat. Đừng gửi thông tin mật.'}</small>
      </>}
      {error && <div className="pet-error" role="alert">{error}</div>}
      <div className="pet-line">
        <textarea ref={input} aria-label="Tin nhắn" placeholder={'Hỏi ' + pet.name + '…'} maxLength={1000}
          rows={2} title="Enter để gửi, Shift + Enter để xuống dòng"
          value={question} onChange={e => setQuestion(e.target.value)} readOnly={!!pending}
          onKeyDown={event => {
            if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
              event.preventDefault();
              void send();
            }
          }} />
        {pending ? <button type="button" className="btn btn-secondary" aria-label="Dừng chờ"
          onClick={() => { request.current?.abort(); request.current = null; setQuestion(pending); setPending(''); thinking(false); }}>
          <X size={18} /></button> :
          <button className="btn btn-primary" aria-label={error ? 'Thử gửi lại' : 'Gửi'} disabled={loading || !question.trim()}>
            <Send size={18} />
          </button>}
      </div>
    </form>
  </section>;
}
