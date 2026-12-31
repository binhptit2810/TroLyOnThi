import { Check, EyeOff, Pencil, Send, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { ApiError } from '../../shared/api/httpClient';
import { ErrorAlert } from '../../shared/components/Alerts';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import { useToast } from '../../shared/components/ToastProvider';
import { QuestionReview } from '../quizzes/QuestionReview';
import { formatAttemptDate } from '../quizzes/QuizLibrary';
import { resolve, review, type Decision, type Item, type Resolution } from './api/moderationApi';
import '../cohorts/bank.css';

const actions = {
  PUBLISH: 'Duyệt và công bố', REQUEST_CHANGES: 'Yêu cầu chỉnh sửa',
  KEEP: 'Giữ nguyên và đánh dấu đã xử lý', HIDE: 'Ẩn câu hỏi', EDIT: 'Sửa câu hỏi',
};
const messages = {
  PUBLISH: 'Đã công bố câu hỏi trong kho đề lớp.', REQUEST_CHANGES: 'Đã gửi góp ý cho người đóng góp.',
  KEEP: 'Đã xử lý báo lỗi và giữ nguyên câu hỏi.', HIDE: 'Đã ẩn câu hỏi và xử lý báo lỗi.',
  EDIT: 'Đã lưu bản sửa và xử lý báo lỗi.',
};

export function ModerationDetail({ item, reports, status, pending, cohortId, onDone }: {
  cohortId?: number; item: Item; reports: boolean; status: string; pending: boolean; onDone: () => void;
}) {
  const [action, setAction] = useState<Decision | Resolution>();
  const notify = useToast();
  const close = () => setAction(undefined);
  const community = cohortId === undefined;
  const count = item.reports.length;
  const descriptions = {
    PUBLISH: community ? 'Công bố toàn bộ ' + item.questions.length + ' câu của “' + item.chapter
      + '” cho mọi học viên đã đăng nhập, gồm đáp án, lời giải và trích dẫn.' : 'Câu hỏi sẽ xuất hiện trong kho đề của “' + item.cohort + '”, chương “' + item.chapter + '”.',
    REQUEST_CHANGES: community ? 'Tác giả sẽ nhận góp ý ở mục Đề đã gửi và có thể gửi lại cả đề.' : 'Người đóng góp sẽ thấy góp ý trong mục Câu đã gửi và có thể sửa rồi gửi lại.',
    KEEP: 'Xác nhận đã xem ' + count + ' báo lỗi. Câu hỏi sẽ tiếp tục xuất hiện trong kho đề.',
    HIDE: 'Câu này sẽ ngừng xuất hiện trong kho đề. ' + count + ' báo lỗi sẽ được đánh dấu đã xử lý. Điểm cũ được giữ nguyên.',
  };
  return <section className="card quiz-panel">
    <div className="quiz-row">
      <span className="pill pill-blue">{reports ? 'Chờ xử lý' : status}</span>
      <small>{community ? 'Đề cá nhân' : item.origin === 'AI' ? 'Từ nháp AI' : 'Tự soạn'} · {formatAttemptDate(item.submittedAt)}</small>
    </div>
    <div><h2>{item.cohort} · {item.chapter}</h2>
      <small>{item.subject} · Người gửi {item.author}</small>
    </div>
    {reports && <div className="moderation-issues">
      <strong>Lý do người học báo lỗi ({count})</strong>
      {item.reports.map(issue => <div key={issue.id}>
        <p>{issue.reason}</p><small>{formatAttemptDate(issue.createdAt)}</small>
      </div>)}
    </div>}
    {item.questions.map((question, i) =>
      <QuestionReview key={i} question={question} number={community && !reports ? i + 1 : item.id} reference />)}
    {reports ? <div className="quiz-actions">
      <button className="btn btn-primary" onClick={() => setAction('EDIT')}><Pencil size={16} /> Sửa câu hỏi</button>
      <button className="btn btn-danger-outline" onClick={() => setAction('HIDE')}><EyeOff size={16} /> Ẩn câu hỏi</button>
      <button className="btn btn-secondary" onClick={() => setAction('KEEP')}><Check size={16} /> Giữ nguyên và xử lý</button>
    </div> : pending && <div className="quiz-actions">
      {item.canReceiveFeedback
        ? <button className="btn btn-secondary" onClick={() => setAction('REQUEST_CHANGES')}><Send size={16} /> Yêu cầu chỉnh sửa</button>
        : <p className="quiz-notice">Tài khoản người gửi đã bị xóa nên không thể nhận góp ý.</p>}
      <button className="btn btn-primary" onClick={() => setAction('PUBLISH')}><Check size={16} /> Duyệt và công bố</button>
    </div>}
    {action === 'EDIT' ? <EditDialog cohortId={cohortId} item={item} onClose={close} onDone={onDone} /> :
      action && <ConfirmDialog title={actions[action] + '?'} danger={action === 'HIDE'}
        confirmLabel={action === 'REQUEST_CHANGES' ? 'Gửi góp ý' : actions[action]} description={descriptions[action]}
        onClose={close} onConfirm={async form => {
          if (action === 'PUBLISH' || action === 'REQUEST_CHANGES') {
            await review(cohortId, item, action, form.get('feedback')?.toString().trim());
          } else {
            await resolve(cohortId, item, action);
          }
          notify(community && action === 'PUBLISH' ? 'Đã công bố cả đề trong kho cộng đồng.' : messages[action]);
          onDone();
        }}>
        {action === 'REQUEST_CHANGES' && <label className="form-field">
          <span className="form-label">Góp ý cho người đóng góp</span>
          <textarea className="form-input lock-reason" name="feedback" maxLength={1000} required rows={4}
            placeholder="Nêu rõ nội dung cần sửa và cách kiểm tra…" />
        </label>}
      </ConfirmDialog>}
  </section>;
}

function EditDialog({ item, cohortId, onClose, onDone }: { cohortId?: number; item: Item; onClose: () => void; onDone: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null);
  const [question, setQuestion] = useState(item.questions[0]);
  const optionalSource = cohortId === undefined && !item.questions[0].quote;
  const optionalExplanation = optionalSource || (cohortId === undefined && !item.questions[0].explanation);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const notify = useToast();
  useEffect(() => {
    const el = dialog.current!;
    el.showModal();
    return () => el.close();
  }, []);

  return <dialog ref={dialog} aria-labelledby="edit-question" className="bank-dialog quiz-page"
    onCancel={event => { event.preventDefault(); if (!busy) onClose(); }}>
    <form onSubmit={async event => {
      event.preventDefault();
      if (busy) return;
      setBusy(true);
      setError('');
      try {
        await resolve(cohortId, item, 'EDIT', question);
        notify(messages.EDIT);
        onDone();
      } catch (err) {
        setError(err instanceof ApiError ? err.message : 'Chưa lưu được câu hỏi. Vui lòng thử lại.');
        setBusy(false);
      }
    }}>
      <header className="quiz-row">
        <h2 id="edit-question">{cohortId ? 'Sửa câu hỏi của lớp' : 'Sửa câu hỏi cộng đồng'}</h2>
        <button type="button" className="bank-close" disabled={busy} aria-label="Đóng" onClick={onClose}><X size={18} /></button>
      </header>
      <div className="bank-body">
        <fieldset className="quiz-fields" disabled={busy}>
          <QuestionReview number={item.id} question={question} onEdit={setQuestion} editableSource
            optionalSource={optionalSource} optionalExplanation={optionalExplanation} />
        </fieldset>
      </div>
      <footer>
        {error && <ErrorAlert message={error} />}
        <small>Bản sửa áp dụng cho lượt làm mới. Điểm cũ được giữ nguyên. {item.reports.length} báo lỗi sẽ được đánh dấu đã xử lý.</small>
        <div className="quiz-actions">
          <button type="button" className="btn btn-secondary" disabled={busy} onClick={onClose}>Hủy</button>
          <button className="btn btn-primary" disabled={busy || question === item.questions[0]}>{busy ? 'Đang lưu…' : 'Lưu và xử lý'}</button>
        </div>
      </footer>
    </form>
  </dialog>;
}
