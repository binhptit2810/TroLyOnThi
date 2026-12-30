import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Send, X } from 'lucide-react';
import { ApiError } from '../../shared/api/httpClient';
import { ErrorAlert } from '../../shared/components/Alerts';
import { useToast } from '../../shared/components/ToastProvider';
import { QuestionReview } from '../quizzes/QuestionReview';
import { contribute, loadBank, reviseContribution, type Contribution, type Receipt } from './api/bankApi';
import { useStudentCohorts } from './useCohorts';
import './bank.css';

interface Props {
  cohortId?: number;
  chapter?: string;
  revision?: Receipt;
  draft?: Contribution & { number: number };
  onClose: () => void;
  onSent: (receipt: Receipt) => void;
}

export function ContributionDialog({ cohortId, chapter = '', draft, revision, onClose, onSent }: Props) {
  const dialog = useRef<HTMLDialogElement>(null);
  const { cohorts, loading, error: cohortError, loadCohorts } = useStudentCohorts();
  const notify = useToast();
  const [id, setId] = useState(cohortId ?? 0);
  const [name, setName] = useState(revision?.chapter ?? draft?.chapter.slice(0, 120) ?? chapter);
  const [choices, setChoices] = useState<string[]>([]);
  const [question, setQuestion] = useState(revision?.editable ?? draft?.question ?? {
    prompt: '', options: ['', '', '', ''], correctIndex: -1, explanation: '', quote: '',
  });
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    const el = dialog.current!;
    el.showModal();
    return () => el.close();
  }, []);

  useEffect(() => {
    setChoices([]);
    if (!id) return;
    const controller = new AbortController();
    loadBank(id, '', controller.signal).then(data => {
      if (!controller.signal.aborted) setChoices(data.chapters);
    }).catch(() => {
      // Chapter suggestions are optional. The member can still enter a name.
    });
    return () => controller.abort();
  }, [id]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (sending || !id) return;
    const options = question.options.map(s => s.trim().replace(/\s+/gu, ' ').toLowerCase());
    if (!name.trim() || !question.prompt.trim() || !question.explanation.trim() || options.includes('')) {
      setError('Hãy điền tên chương, câu hỏi, bốn phương án và lời giải.');
      return;
    }
    if (new Set(options).size !== 4 || question.correctIndex < 0) {
      setError('Hãy nhập bốn phương án khác nhau và chọn một đáp án đúng.');
      return;
    }
    if (question.quote.trim().replace(/\s+/gu, ' ').length < 10) {
      setError('Nguồn cần có ít nhất 10 ký tự.');
      return;
    }
    setSending(true);
    setError('');
    try {
      const receipt = revision ? await reviseContribution(id, revision, name.trim(), question)
        : await contribute(id, { chapter: name.trim(), question, lecture: draft?.lecture });
      notify('Đã gửi câu hỏi cho trưởng nhóm duyệt.');
      onSent(receipt);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Không gửi được câu hỏi. Vui lòng thử lại.');
      setSending(false);
    }
  }

  return <dialog ref={dialog} className="bank-dialog quiz-page" aria-labelledby="contribute-title"
    onCancel={event => { event.preventDefault(); if (!sending) onClose(); }}>
    <form onSubmit={submit}>
      <header className="quiz-row">
        <h2 id="contribute-title">{revision ? 'Sửa câu hỏi theo góp ý' : draft ? 'Đóng góp câu từ bản nháp AI' : 'Đóng góp câu hỏi'}</h2>
        <button className="bank-close" aria-label="Đóng" type="button" disabled={sending} onClick={onClose}><X size={20} /></button>
      </header>
      <div className="bank-body">
        {loading ? <p>Đang tải lớp học phần…</p> : cohortError ?
          <ErrorAlert message={cohortError} action={<button type="button" className="btn btn-secondary"
            onClick={() => void loadCohorts()}>Thử lại</button>} /> : !cohorts.length ?
          <p>Hãy tham gia một lớp học phần trong Ôn tập chung trước khi gửi câu hỏi.</p> :
          <fieldset disabled={sending} className="quiz-fields">
            {revision && <p className="bank-feedback"><strong>Góp ý của trưởng nhóm</strong><br />{revision.feedback}</p>}
            <div className="bank-fields">
              <label className="form-field"><span className="form-label">Lớp học phần</span>
                <select required className="form-input" value={id || ''} disabled={!!cohortId}
                  onChange={e => setId(Number(e.target.value))}>
                  <option value="">Chọn lớp nhận câu hỏi</option>
                  {cohorts.map(c => <option key={c.id} value={c.id}>{c.name} · {c.subjectName}</option>)}
                </select>
              </label>
              <label className="form-field"><span className="form-label">Chương</span>
                <input className="form-input" list="bank-chapters" required maxLength={120}
                  value={name} placeholder="Chọn hoặc nhập tên chương" onChange={e => setName(e.target.value)} />
                <datalist id="bank-chapters">{choices.map(c => <option key={c} value={c} />)}</datalist>
              </label>
            </div>
            <QuestionReview question={question} number={draft?.number ?? 1}
              onEdit={draft ? undefined : setQuestion} editableSource={!draft && revision?.origin !== 'AI'} />
          </fieldset>}
      </div>
      <footer>
        {error && <ErrorAlert message={error} />}
        <small>Trưởng nhóm sẽ duyệt câu hỏi, các phương án, đáp án, lời giải và nguồn. Nội dung chỉ được chia sẻ trong lớp đã chọn.</small>
        <div className="quiz-actions">
          <button type="button" disabled={sending} className="btn btn-secondary" onClick={onClose}>Hủy</button>
          <button type="submit" className="btn btn-primary" disabled={sending || !id || loading || !!cohortError || !cohorts.length}>
            <Send size={16} />{sending ? 'Đang gửi…' : revision ? 'Gửi lại để duyệt' : 'Gửi duyệt'}
          </button>
        </div>
      </footer>
    </form>
  </dialog>;
}
