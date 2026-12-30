import { useEffect, useState } from 'react';
import { apiRequest } from '../../shared/api/httpClient';

const actions = {
  LOCK: 'Khóa tài khoản', UNLOCK: 'Mở khóa tài khoản', PUBLISH: 'Duyệt đề',
  REQUEST_CHANGES: 'Yêu cầu sửa đề', EDIT: 'Sửa câu hỏi', HIDE: 'Ẩn câu hỏi', KEEP: 'Giữ câu hỏi',
};
type Entry = { id: number; actorId: number; targetId: number; action: keyof typeof actions; occurredAt: string };

export function AuditLog() {
  const [entries, setEntries] = useState<Entry[]>([]);
  const [page, setPage] = useState<number[]>([]);
  const [status, setStatus] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    setEntries([]);
    setStatus('Đang tải nhật ký…');
    const before = page.at(-1);
    apiRequest<Entry[]>('/api/v1/admin/audit' + (before ? '?before=' + before : ''), { signal })
      .then(data => {
        if (signal.aborted) return;
        setEntries(data);
        setStatus(data.length ? '' : 'Không còn hoạt động nào.');
      }).catch(() => { if (!signal.aborted) setStatus('Không tải được nhật ký.'); });
    return () => controller.abort();
  }, [page]);
  return <section className="admin-table-card" aria-label="Nhật ký quản trị">
    <div className="admin-table-head">
      <h2 className="admin-table-title">Nhật ký quản trị</h2>
      <button className="btn btn-secondary btn-sm" onClick={() => setPage([])}>Mới nhất</button>
    </div>
    {status && <div role="status" className="admin-table-empty">{status}</div>}
    {entries.map(item => <article key={item.id} className="moderation-recent">
      <strong>{actions[item.action]} #{item.targetId}</strong>
      <small>Quản trị viên #{item.actorId} · {new Date(item.occurredAt).toLocaleString('vi-VN')}</small>
    </article>)}
    <div className="panel-head-actions">
      {!!page.length && <button className="btn btn-secondary btn-sm" onClick={() => setPage(page.slice(0, -1))}>Trang trước</button>}
      {entries.length === 25 && <button className="btn btn-secondary btn-sm"
        onClick={() => setPage([...page, entries[entries.length - 1].id])}>Cũ hơn</button>}
    </div>
  </section>;
}
