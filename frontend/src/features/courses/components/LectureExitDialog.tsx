import { dismissDialog } from '../../../shared/components/dismissDialog';
import { useCallback, useEffect, useRef, useState, type RefObject } from 'react';
import { useBeforeUnload, useBlocker, useOutletContext } from 'react-router-dom';

interface Props {
  title?: string;
  dirty: boolean;
  canSave: boolean;
  saving: boolean;
  onSave: () => Promise<boolean>;
}

export function LectureExitDialog({ title, dirty, canSave, saving, onSave }: Props) {
  const { beforeLogout } = useOutletContext<{
    beforeLogout: RefObject<((proceed: () => void) => void) | null>;
  }>();
  const [logout, setLogout] = useState<(() => void) | null>(null);
  const dialog = useRef<HTMLDialogElement>(null);
  const blocker = useBlocker(dirty);
  const open = blocker.state === 'blocked' || !!logout;

  useBeforeUnload(useCallback((event) => {
    if (!dirty) return;
    event.preventDefault();
    event.returnValue = true;
  }, [dirty]));

  // Đăng xuất hủy phiên trước khi chuyển trang nên phải hỏi trước khi gọi API.
  useEffect(() => {
    beforeLogout.current = dirty ? proceed => setLogout(() => proceed) : null;
    return () => { beforeLogout.current = null; };
  }, [dirty, beforeLogout]);

  useEffect(() => {
    if (open) dialog.current?.showModal();
    else dialog.current?.close();
  }, [open]);

  function cancel() {
    setLogout(null);
    blocker.reset?.();
  }

  function leave() {
    if (logout) {
      setLogout(null);
      logout();
    } else {
      blocker.proceed?.();
    }
  }

  async function saveAndLeave() {
    if (await onSave()) leave();
    else cancel();
  }

  const dismiss = () => dismissDialog(dialog.current, cancel);

  return (
    <dialog ref={dialog} className="lecture-exit" aria-labelledby="exit-title"
      onCancel={event => { event.preventDefault(); if (!saving) dismiss(); }}>
      <div className="modal-card">
        <h2 id="exit-title" className="modal-title">{title ?? 'Bạn muốn lưu bài giảng trước khi rời trang?'}</h2>
        <p>Nếu rời trang mà không lưu, bạn sẽ mất các thay đổi vừa thực hiện.</p>
        {!canSave && !saving && <p>Hãy quay lại kiểm tra nội dung hoặc chờ xử lý xong để lưu.</p>}
        <button className="btn btn-primary" disabled={!canSave} onClick={saveAndLeave}>
          {saving ? 'Đang lưu…' : 'Lưu và rời trang'}
        </button>
        <button className="btn btn-secondary" disabled={saving} onClick={dismiss}>Tiếp tục chỉnh sửa</button>
        <button className="btn btn-danger-outline" disabled={saving} onClick={leave}>Rời trang không lưu</button>
      </div>
    </dialog>
  );
}
