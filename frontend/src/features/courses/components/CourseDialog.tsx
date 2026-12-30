import { dismissDialog } from '../../../shared/components/dismissDialog';
import { ConfirmDialog } from '../../../shared/components/ConfirmDialog';
import { BookOpen, FileText, Layers, X } from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import type { CourseSession } from '../types';

export type Target = {
  kind: 'course' | 'session' | 'lesson';
  action: 'create' | 'edit' | 'delete';
  id?: number;
  name?: string;
  sessionId?: number;
  warning?: string;
};

const labels = { course: 'môn học', session: 'buổi học', lesson: 'bài học' };
const examples = {
  course: 'Ví dụ: Cơ sở dữ liệu',
  session: 'Ví dụ: Mô hình quan hệ',
  lesson: 'Ví dụ: Khóa chính và khóa ngoại',
};

interface Props {
  target: Target;
  sessions: CourseSession[];
  onClose: () => void;
  onSubmit: (name: string, sessionId: number, position?: number) => Promise<void>;
}

export function CourseDialog(props: Props) {
  const { target, onClose, onSubmit } = props;
  if (target.action !== 'delete') return <CourseForm {...props} />;

  const title = 'Xóa ' + labels[target.kind];
  return (
    <ConfirmDialog
      title={title + '?'}
      description={<>Bạn muốn xóa <strong>“{target.name}”</strong>? {target.warning} Bạn có thể khôi phục từ thùng rác trong 30 ngày.</>}
      confirmLabel={title}
      onClose={onClose}
      onConfirm={() => onSubmit(target.name ?? '', target.sessionId ?? 0)}
    />
  );
}

function CourseForm({ target, sessions, onClose, onSubmit }: Props) {
  const { kind, action } = target;
  const dialog = useRef<HTMLDialogElement>(null);
  const [name, setName] = useState(target.name ?? '');
  const [sessionId, setSessionId] = useState(target.sessionId ?? 0);
  const [position, setPosition] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const Icon = { course: BookOpen, session: Layers, lesson: FileText }[kind];
  const label = labels[kind];
  const title = (action === 'create' ? 'Tạo ' : 'Chỉnh sửa ') + label;

  useEffect(() => {
    const node = dialog.current!;
    node.showModal();
    node.querySelector('input')?.select();
    return () => node.close();
  }, []);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    if (name.trim().length < 2) {
      setError('Tên ' + label + ' cần ít nhất 2 ký tự.');
      return;
    }
    setBusy(true);
    setError('');
    try {
      await onSubmit(name.trim(), sessionId, position ? Number(position) : undefined);
      onClose();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Chưa lưu được thay đổi. Vui lòng thử lại.');
      setBusy(false);
    }
  }

  const dismiss = () => dismissDialog(dialog.current, onClose);

  return (
    <dialog className="library-dialog" ref={dialog} aria-labelledby="library-title"
      onCancel={event => { event.preventDefault(); if (!busy) dismiss(); }}>
      <form className="modal-card" onSubmit={submit}>
        <div className="modal-header">
          <h2 id="library-title" className="modal-title"><Icon size={21} /> {title}</h2>
          <button type="button" className="library-tool" aria-label="Đóng" disabled={busy} onClick={dismiss}><X size={18} /></button>
        </div>
        <label className="form-field">
          <span className="form-label">Tên {label}</span>
          <input className="form-input" placeholder={examples[kind]} maxLength={200} required
            value={name} onChange={event => setName(event.target.value)} disabled={busy} />
        </label>
        {kind === 'lesson' && (
          <label className="form-field">
            <span className="form-label">Buổi học</span>
            <select className="form-input" value={sessionId} disabled={busy} required
              onChange={event => setSessionId(Number(event.target.value))}>
              {sessions.map((group, index) => (
                <option key={group.id} value={group.id}>Buổi {index + 1} · {group.name}</option>
              ))}
            </select>
          </label>
        )}
        {kind === 'lesson' && action === 'create' && (
          <details>
            <summary>Thứ tự tùy chọn</summary>
            <label className="form-field">
              <span className="form-label">Vị trí trong toàn môn (không trùng)</span>
              <input type="number" min={1} max={2147483646} step={1} className="form-input"
                value={position} onChange={event => setPosition(event.target.value)} placeholder="Tự xếp cuối" />
            </label>
          </details>
        )}
        {error && <ErrorAlert message={error} />}
        <div className="panel-head-actions">
          <button type="button" onClick={dismiss} disabled={busy} className="btn btn-secondary">Hủy</button>
          <button className="btn btn-primary" disabled={busy}>
            {busy ? 'Đang xử lý…' : action === 'edit' ? 'Lưu thay đổi' : kind === 'lesson' ? 'Tạo và mở bài' : title}
          </button>
        </div>
      </form>
    </dialog>
  );
}
