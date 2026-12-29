import { Minus, Send, Settings, Trash2, X } from 'lucide-react';
import { useEffect, useRef, useState, type CSSProperties } from 'react';
import { useMatch } from 'react-router-dom';
import { ApiError } from '../../shared/api/httpClient';
import { listModels, type Model } from '../quizzes/quizApi';
import { ask, getStreak, type Pet, type Streak, type Turn } from './petApi';
import { PetArt } from './PetArt';

interface Props {
  pet: Pet;
  open: boolean;
  style: CSSProperties;
  edit: () => void;
  close: () => void;
  thinking: (value: boolean) => void;
}

export function PetChat({ pet, open, style, edit, close, thinking }: Props) {
  const lecture = useMatch('/courses/:courseId/chapters/:chapterId/lecture');
  const [attach, setAttach] = useState(false);
  const [models, setModels] = useState<Model[]>([]);
  const [model, setModel] = useState('');
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(false);
  const [retry, setRetry] = useState(0);
  const [turns, setTurns] = useState<Turn[]>([]);
  const [question, setQuestion] = useState('');
  const [pending, setPending] = useState('');
  const [error, setError] = useState('');
  const [streak, setStreak] = useState<Streak>();
  const input = useRef<HTMLInputElement>(null);
  const log = useRef<HTMLDivElement>(null);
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
    if (!open) return;
    input.current?.focus();
    const controller = new AbortController();
    getStreak(controller.signal).then(setStreak).catch(() => setStreak(undefined));
    return () => controller.abort();
  }, [open]);

  useEffect(() => () => {
    request.current?.abort();
    thinking(false);
  }, [thinking]);

  useEffect(() => {
    if (open && log.current) log.current.scrollTop = log.current.scrollHeight;
  }, [turns, pending, open, error]);

  function clear() {
    setTurns([]);
    setError('');
    setQuestion('');
  }

  async function send() {
    const text = question.trim();
    if (!text || !model || request.current) return;
    const controller = new AbortController();
    request.current = controller;
    setError('');
    setPending(text);
    setQuestion('');
    thinking(true);
    try {
      const lesson = attach && lecture ? {
        courseId: Number(lecture.params.courseId), chapterId: Number(lecture.params.chapterId),
      } : undefined;
      const { answer } = await ask(model, text, turns, controller.signal, lesson);
      setTurns(previous => [...previous.slice(-19), { question: text, answer }]);
    } catch (err) {
      if (controller.signal.aborted) return;
      setQuestion(text);
      setError(err instanceof ApiError ? err.message : 'Không nhận được trả lời. Vui lòng thử lại.');
    } finally {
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
    <div className="pet-log" ref={log} role="log" aria-live="polite">
      <p>Chào bạn! Hôm nay mình cùng ôn phần nào?</p>
      {turns.map(({ question: q, answer }, index) => <div key={index}>
        <p className="pet-mine">{q}</p><p>{answer}</p>
      </div>)}
      {pending && <><p className="pet-mine">{pending}</p><p>Đang suy nghĩ…</p></>}
    </div>
    <form onSubmit={event => { event.preventDefault(); void send(); }}>
      {loading ? <small>Đang tải mô hình…</small> : loadError || !models.length ?
        <div className="pet-line"><small>{loadError ? 'Chưa tải được mô hình.' : 'Chưa có mô hình AI khả dụng.'}</small>
          <button type="button" className="btn btn-secondary btn-sm" onClick={() => setRetry(v => v + 1)}>Thử lại</button>
        </div> : <>
        <select aria-label="Mô hình AI" value={model} disabled={!!pending}
          onChange={e => { setModel(e.target.value); setTurns([]); setError(''); }}>
          {!model && <option value="">Chọn mô hình AI</option>}
          {models.map(m => <option key={m.id} value={m.id}>{m.label}</option>)}
        </select>
        {model.startsWith('grok-') && <small>Grok có thể tính phí cho mỗi tin nhắn gửi đi.</small>}
        {lecture && <label className="pet-check"><input type="checkbox" checked={attach} disabled={!!pending}
          onChange={e => { setAttach(e.target.checked); setTurns([]); }} /> Gửi tối đa 5.000 ký tự đầu của bài đã lưu</label>}
        <small>AI nhận câu hỏi và tối đa 3 lượt chat trước. Đừng gửi thông tin mật. Đổi mô hình hoặc trang sẽ xóa hội thoại.</small>
      </>}
      {error && <div className="pet-error" role="alert">{error}</div>}
      <div className="pet-line">
        <input ref={input} aria-label="Tin nhắn" placeholder={'Hỏi ' + pet.name + '…'} maxLength={1000}
          value={question} onChange={e => setQuestion(e.target.value)} readOnly={!!pending} />
        {pending ? <button type="button" className="btn btn-secondary" aria-label="Dừng chờ"
          onClick={() => { request.current?.abort(); request.current = null; setQuestion(pending); setPending(''); thinking(false); }}>
          <X size={18} /></button> :
          <button className="btn btn-primary" aria-label={error ? 'Thử gửi lại' : 'Gửi'} disabled={!model || !question.trim()}>
            <Send size={18} />
          </button>}
      </div>
    </form>
  </section>;
}
