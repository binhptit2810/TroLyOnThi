import { Flag } from 'lucide-react';
import { useState } from 'react';
import { ConfirmDialog } from '../../shared/components/ConfirmDialog';
import { useToast } from '../../shared/components/ToastProvider';
import { reportQuestion } from '../cohorts/api/bankApi';
import type { QuestionState } from './attemptApi';

export function ReportQuestion({ cohortId, quizId, index, state }: {
  cohortId: number; quizId: number; index: number; state: QuestionState;
}) {
  const [open, setOpen] = useState(false);
  const [sent, setSent] = useState<number[]>([]);
  const notify = useToast();
  if (state === 'WITHDRAWN') return <p className="quiz-notice">Câu này đã được sửa hoặc ẩn sau khi bạn nộp bài.</p>;
  const reported = state === 'REPORTED' || sent.includes(index);
  return <div className="quiz-actions">
    <button className="btn btn-secondary btn-sm" disabled={reported} onClick={() => setOpen(true)}>
      <Flag size={16} />{reported ? 'Đã báo lỗi' : 'Báo lỗi câu hỏi'}
    </button>
    {open && <ConfirmDialog title={'Báo lỗi câu ' + (index + 1)} danger={false}
      description="Quản trị viên sẽ đối chiếu câu hỏi với đáp án, lời giải và nguồn tham khảo."
      confirmLabel="Gửi báo lỗi" onClose={() => setOpen(false)}
      onConfirm={async form => {
        await reportQuestion(cohortId, quizId, index, String(form.get('reason')).trim());
        setSent(previous => [...previous, index]);
        notify('Đã gửi báo lỗi cho quản trị viên.');
      }}>
      <label className="form-field"><span className="form-label">Lý do báo lỗi</span>
        <textarea name="reason" required maxLength={1000} rows={4} className="form-input lock-reason"
          placeholder="Mô tả nội dung sai hoặc phần chưa rõ…" />
      </label>
    </ConfirmDialog>}
  </div>;
}
