import { dismissDialog } from './dismissDialog';
import { TriangleAlert, CircleCheck, X } from 'lucide-react';
import { useEffect, useId, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { ApiError } from '../api/httpClient';
import { ErrorAlert } from './Alerts';

type Props = {
  title: string;
  description: ReactNode;
  confirmLabel: string;
  danger?: boolean;
  children?: ReactNode;
  onClose: () => void;
  onConfirm: (data: FormData) => Promise<void>;
};

export function ConfirmDialog({
  title, description, confirmLabel, danger = true, children, onClose, onConfirm,
}: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const id = useId();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const Icon = danger ? TriangleAlert : CircleCheck;

  useEffect(() => {
    const dialog = ref.current!;
    dialog.showModal();
    dialog.querySelector<HTMLElement>('input, textarea, .confirm-cancel')?.focus();
    return () => dialog.close();
  }, []);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const data = new FormData(event.currentTarget);
    setBusy(true);
    setError('');
    try {
      await onConfirm(data);
      onClose();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Chưa thể thực hiện thao tác. Vui lòng thử lại.');
      setBusy(false);
    }
  }

  const dismiss = () => dismissDialog(ref.current, onClose);

  return (
    <dialog ref={ref} className={`confirm-dialog${danger ? ' is-danger' : ''}`}
      aria-labelledby={id} aria-describedby={id + '-description'}
      onCancel={(event) => { event.preventDefault(); if (!busy) dismiss(); }}
      onClick={(event) => { if (event.target === event.currentTarget && !busy) dismiss(); }}>
      <form className="modal-card" onSubmit={submit} aria-busy={busy}>
        <div className="modal-header">
          <span className="confirm-icon"><Icon size={22} aria-hidden="true" /></span>
          <h2 className="modal-title" id={id}>{title}</h2>
          <button type="button" className="confirm-close" aria-label="Đóng" disabled={busy} onClick={dismiss}>
            <X size={19} />
          </button>
        </div>
        <p id={id + '-description'}>{description}</p>
        {children && <fieldset disabled={busy}>{children}</fieldset>}
        {error && <ErrorAlert message={error} />}
        <div className="confirm-actions">
          <button type="button" className="btn btn-secondary confirm-cancel" disabled={busy} onClick={dismiss}>Hủy</button>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {busy ? 'Đang xử lý…' : confirmLabel}
          </button>
        </div>
      </form>
    </dialog>
  );
}
