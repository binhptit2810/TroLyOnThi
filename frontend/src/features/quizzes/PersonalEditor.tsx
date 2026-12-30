import { Plus, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { ApiError } from '../../shared/api/httpClient';
import { ErrorAlert } from '../../shared/components/Alerts';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import { useToast } from '../../shared/components/ToastProvider';
import type { CourseSummary } from '../courses/types';
import { QuestionReview } from './QuestionReview';
import { getQuiz, savePersonal, type Question, type QuizSummary } from './quizApi';

const blank = (): Question => ({
  prompt: '', options: ['', '', '', ''], correctIndex: -1, explanation: '', quote: '',
});
const normalize = (s: string) => s.trim().replace(/\s+/g, ' ').toLowerCase();

function validate(questions: Question[]) {
  const prompts = new Set<string>();
  for (const [i, q] of questions.entries()) {
    const label = 'Câu ' + (i + 1) + ' · ';
    if (!q.prompt.trim()) return label + 'Hãy nhập nội dung câu hỏi.';
    if (prompts.has(normalize(q.prompt))) return label + 'Nội dung trùng với câu trước.';
    prompts.add(normalize(q.prompt));
    if (q.options.some(v => !v.trim()) || new Set(q.options.map(normalize)).size !== 4)
      return label + 'Nhập đủ 4 phương án khác nhau.';
    if (q.correctIndex < 0) return label + 'Chọn một đáp án đúng.';
  }
  return '';
}

interface Props {
  quiz?: QuizSummary;
  courses: CourseSummary[];
  onClose: () => void;
  onSaved: () => void;
}

export function PersonalEditor({ quiz, courses, onClose, onSaved }: Props) {
  const modal = useRef<HTMLDialogElement>(null);
  const body = useRef<HTMLDivElement>(null);
  const [title, setTitle] = useState(quiz?.title ?? '');
  const [course, setCourse] = useState(String(quiz?.courseId ?? ''));
  const [questions, setQuestions] = useState<Question[]>(quiz ? [] : [blank()]);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const [dirty, setDirty] = useState(false);
  const [confirm, setConfirm] = useState<number | 'exit'>();
  const notify = useToast();

  useEffect(() => {
    const dialog = modal.current!;
    dialog.showModal();
    const ctrl = new AbortController();
    if (quiz) getQuiz(quiz.id, ctrl.signal).then(data => {
      if (!ctrl.signal.aborted) setQuestions(data.questions);
    }).catch(() => {
      if (!ctrl.signal.aborted) setError('Không tải được đề. Hãy làm mới kho đề và thử lại.');
    });
    return () => { ctrl.abort(); dialog.close(); };
  }, [quiz]);

  function close() {
    if (!saving) {
      if (dirty) setConfirm('exit');
      else onClose();
    }
  }

  function change(items: Question[]) {
    setDirty(true);
    setError('');
    setQuestions(items);
  }

  return <dialog ref={modal} className="bank-dialog quiz-page" aria-labelledby="personal-heading"
    onCancel={e => { e.preventDefault(); close(); }}>
    <form onSubmit={async e => {
      e.preventDefault();
      if (saving || !questions.length) return;
      const message = title.trim() ? validate(questions) : 'Hãy nhập tên đề.';
      if (message) { setError(message); return; }
      setSaving(true);
      try {
        await savePersonal(quiz?.id, title.trim(), course ? Number(course) : null, questions);
        notify(quiz ? 'Đã lưu phiên bản mới.' : 'Đã tạo đề thủ công.');
        onSaved();
      } catch (err) {
        setError(err instanceof ApiError ? err.message : 'Không lưu được đề. Hãy thử lại.');
        setSaving(false);
      }
    }}>
      <header className="quiz-row">
        <h2 id="personal-heading">{quiz ? 'Sửa đề cá nhân' : 'Tạo đề thủ công'}</h2>
        <button type="button" className="bank-close" aria-label="Đóng" onClick={close} disabled={saving}><X size={18} /></button>
      </header>
      <div className="bank-body" ref={body}>
        {!questions.length && !error && <p role="status">Đang tải đề…</p>}
        <fieldset className="quiz-fields" disabled={saving || !questions.length}>
          <label className="form-field"><span className="form-label">Tên đề</span>
            <input className="form-input" required maxLength={180} value={title}
              onChange={e => { setTitle(e.target.value); setDirty(true); setError(''); }} />
          </label>
          {!quiz && <label className="form-field"><span className="form-label">Môn học (tùy chọn)</span>
            <select className="form-input" value={course} onChange={e => { setCourse(e.target.value); setDirty(true); }}>
              <option value="">Chưa phân môn</option>
              {courses.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </label>}
          {quiz && <p className="quiz-notice">Điểm cũ được giữ nguyên. Muốn cập nhật đề cộng đồng, hãy gửi bản mới để admin duyệt lại.</p>}
          {questions.map((q, i) => <QuestionReview key={i} question={q} number={i + 1} optionalExplanation
            onEdit={updated => change(questions.map((item, j) => i === j ? updated : item))}
            onRemove={questions.length > 1 ? () => setConfirm(i) : undefined} />)}
        </fieldset>
      </div>
      <footer>
        {error && <ErrorAlert message={error} />}
        <div className="quiz-actions">
          <button type="button" className="btn btn-secondary btn-sm" disabled={saving || !questions.length || questions.length >= 10}
            onClick={() => {
              change([...questions, blank()]);
              requestAnimationFrame(() => body.current?.querySelector<HTMLTextAreaElement>('.quiz-question:last-of-type textarea')?.focus());
            }}><Plus size={16} /> Thêm câu ({questions.length}/10)</button>
          <button className="btn btn-primary btn-sm" disabled={saving || !questions.length || (!!quiz && !dirty)}>
            {saving ? 'Đang lưu…' : 'Lưu đề'}
          </button>
        </div>
      </footer>
    </form>
    {confirm !== undefined && <ConfirmDialog title={confirm === 'exit' ? 'Bỏ thay đổi?' : 'Bỏ câu ' + (confirm + 1) + '?'}
      description={confirm === 'exit' ? 'Nội dung vừa chỉnh sửa sẽ không được lưu.' : 'Câu này sẽ được bỏ khỏi bản đang soạn.'}
      confirmLabel={confirm === 'exit' ? 'Bỏ thay đổi' : 'Bỏ câu'} onClose={() => setConfirm(undefined)}
      onConfirm={async () => {
        if (confirm === 'exit') onClose();
        else change(questions.filter((_, i) => i !== confirm));
      }} />}
  </dialog>;
}
