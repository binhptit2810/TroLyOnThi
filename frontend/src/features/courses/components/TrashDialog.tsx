import { RotateCcw, Trash2, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { dismissDialog } from '../../../shared/components/dismissDialog';
import { listTrash, restoreItem } from '../api/coursesApi';
import type { TrashItem } from '../types';

const label = { COURSE: 'Môn học', SESSION: 'Buổi học', CHAPTER: 'Bài học' };

export function TrashDialog({ onClose, onRestore }: {
  onClose: () => void;
  onRestore: (courseId: number) => void;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  const [items, setItems] = useState<TrashItem[]>();
  const [busy, setBusy] = useState<TrashItem>();
  const [error, setError] = useState('');
  const dismiss = () => dismissDialog(dialog.current, onClose);

  useEffect(() => {
    const node = dialog.current!;
    node.showModal();
    const controller = new AbortController();
    listTrash(controller.signal).then(setItems).catch(() => {
      if (!controller.signal.aborted) setError('Không thể tải thùng rác. Hãy đóng rồi mở lại.');
    });
    return () => { controller.abort(); node.close(); };
  }, []);

  async function restore(item: TrashItem) {
    setBusy(item);
    setError('');
    try {
      await restoreItem(item);
      onRestore(item.courseId);
      dismiss();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể khôi phục. Hãy thử lại.');
      setBusy(undefined);
    }
  }

  return (
    <dialog className="library-dialog" ref={dialog} aria-labelledby="trash-title"
      onCancel={e => { e.preventDefault(); if (!busy) dismiss(); }}>
      <div className="modal-card">
        <div className="modal-header">
          <h2 id="trash-title" className="modal-title"><Trash2 size={20} /> Thùng rác</h2>
          <button className="library-tool" aria-label="Đóng" disabled={!!busy} onClick={dismiss}><X size={18} /></button>
        </div>
        <p>Nội dung được giữ 30 ngày. Khôi phục môn hoặc buổi sẽ lấy lại các bài đã xóa cùng lúc.</p>
        {error && <ErrorAlert message={error} />}
        {!items && !error && <p role="status">Đang tải…</p>}
        {items?.length === 0 && <p>Thùng rác trống.</p>}
        {items?.map(item => (
          <article className="trash-entry" key={item.kind + item.id}>
            <small>{label[item.kind]}{item.parent && ' · ' + item.parent}</small>
            <strong>{item.name}</strong>
            <small>Khôi phục trước {new Date(item.expiresAt).toLocaleString('vi-VN')}</small>
            {item.blocked ? <small>Hãy khôi phục môn hoặc buổi học trước.</small> :
              <button className="btn btn-secondary btn-sm" disabled={!!busy} onClick={() => void restore(item)}>
                <RotateCcw size={16} /> {busy === item ? 'Đang khôi phục…' : 'Khôi phục'}
              </button>}
          </article>
        ))}
      </div>
    </dialog>
  );
}
