import { Trash2 } from 'lucide-react';
import type { Question } from './quizApi';

interface Props {
  question: Question;
  number: number;
  sourceName?: string;
  selected?: number;
  onEdit?: (question: Question) => void;
  onRemove?: () => void;
  editableSource?: boolean;
  optionalSource?: boolean;
  reference?: boolean;
  optionalExplanation?: boolean;
}

export function QuestionReview({ question, number, sourceName, selected, onEdit, onRemove, editableSource, optionalSource, reference, optionalExplanation }: Props) {
  const q = question;
  return (
    <article className="card quiz-panel quiz-question">
      <div className="quiz-row">
        <span className="pill pill-blue">Câu {number}</span>
        <span className={q.correctIndex < 0 ? 'pill pill-neutral' : 'pill pill-success'} aria-live="polite">
          {q.correctIndex < 0 ? 'Chưa chọn đáp án' : 'Đáp án đúng · ' + 'ABCD'[q.correctIndex]}
        </span>
        {selected !== undefined && (
          <span className={'pill ' + (selected < 0 ? 'pill-neutral' : selected === q.correctIndex ? 'pill-success' : 'pill-danger')}>
            {selected < 0 ? 'Bỏ trống' : selected === q.correctIndex ? 'Trả lời đúng' : 'Trả lời sai'}
          </span>
        )}
        {onRemove && <button type="button" className="btn btn-danger-outline btn-sm" onClick={onRemove}>
          <Trash2 size={15} /> Bỏ câu
        </button>}
      </div>
      {onEdit ? (
        <label className="form-field">
          <span className="form-label">Câu hỏi</span>
          <textarea className="form-input" rows={2} maxLength={600} value={q.prompt}
            onChange={e => onEdit({ ...q, prompt: e.target.value })} />
        </label>
      ) : <h3>{q.prompt}</h3>}
      {onEdit && <small>Chọn nút tròn để đánh dấu đáp án đúng.</small>}
      {q.options.map((text, i) => (
        <div key={i} className={`quiz-option${i === q.correctIndex ? ' is-answer' : i === selected ? ' is-wrong' : ''}`}>
          {onEdit && <input type="radio" name={'answer-' + number} aria-label={'Đáp án đúng ' + 'ABCD'[i]}
            checked={i === q.correctIndex} onChange={() => onEdit({ ...q, correctIndex: i })} />}
          <b>{'ABCD'[i]}.</b>
          {onEdit ? (
            <textarea rows={2} maxLength={400} className="form-input" value={text}
              aria-label={'Phương án ' + 'ABCD'[i]}
              onChange={e => onEdit({ ...q, options: q.options.map((opt, index) => i === index ? e.target.value : opt) })} />
          ) : <span>{text}{i === selected && <strong> · Bạn chọn</strong>}{i === q.correctIndex && <strong> · Đáp án đúng</strong>}</span>}
        </div>
      ))}
      {onEdit ? (
        <label className="form-field">
          <span className="form-label">Lời giải{optionalExplanation && ' (tùy chọn)'}</span>
          <textarea className="form-input" rows={3} maxLength={1200} value={q.explanation}
            onChange={e => onEdit({ ...q, explanation: e.target.value })} />
        </label>
      ) : q.explanation && <p><strong>Lời giải · </strong>{q.explanation}</p>}
      {editableSource && onEdit ? (
        <label className="form-field">
          <span className="form-label">Nguồn tham khảo{optionalSource && ' (tùy chọn)'}</span>
          <textarea className="form-input" rows={2} minLength={10} maxLength={600} required={!optionalSource} value={q.quote}
            placeholder="Tên tài liệu và trang hoặc đoạn trích, từ 10 ký tự"
            onChange={e => onEdit({ ...q, quote: e.target.value })} />
        </label>
      ) : q.quote && <blockquote><strong>{reference ? 'Nguồn tham khảo' : 'Trích từ bài giảng'}{sourceName && ' · ' + sourceName}</strong><br />“{q.quote}”</blockquote>}
    </article>
  );
}
