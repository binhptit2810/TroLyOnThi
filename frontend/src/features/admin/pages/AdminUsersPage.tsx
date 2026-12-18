import { ConfirmDialog } from '../../../shared/components/ConfirmDialog';
import { useToast } from '../../../shared/components/ToastProvider';
import { CheckCircle2, Clock, Lock, RefreshCw, Search, Unlock, Users } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import { useAuth } from '../../auth/context/AuthContext';
import type { UserRole, UserStatus } from '../../auth/types';
import { fetchAdminUsers, updateAdminUserStatus } from '../api/adminApi';
import type { AdminUserSummary } from '../types';

function formatDate(iso: string): string {
  try {
    return new Intl.DateTimeFormat('vi-VN', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    }).format(new Date(iso));
  } catch {
    return iso;
  }
}

export function AdminUsersPage() {
  const notify = useToast();
  const { user: currentUser } = useAuth();
  const [users, setUsers] = useState<AdminUserSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState<UserRole | ''>('');
  const [statusFilter, setStatusFilter] = useState<UserStatus | ''>('');
  const [revision, setRevision] = useState(0);
  const [confirmId, setConfirmId] = useState<number | null>(null);
  const targetUser = users.find((item) => item.id === confirmId);
  const locking = targetUser?.status === 'ACTIVE';

  const loadUsers = useCallback(
    async (signal?: AbortSignal) => {
      setLoading(true);
      setError(null);
      try {
        const items = await fetchAdminUsers(
          { search, role: roleFilter, status: statusFilter },
          signal,
        );
        if (!signal?.aborted) setUsers(items);
      } catch (err) {
        if (signal?.aborted) return;
        setUsers([]);
        setError(
          err instanceof ApiError
            ? err.message
            : 'Không thể tải danh sách người dùng. Vui lòng thử lại.',
        );
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [search, roleFilter, statusFilter],
  );

  useEffect(() => {
    setConfirmId(null);
    setLoading(true);
    const controller = new AbortController();
    const timer = window.setTimeout(() => {
      void loadUsers(controller.signal);
    }, 150);
    return () => {
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [loadUsers, revision]);

  async function handleToggleStatus(target: AdminUserSummary, data: FormData) {
    const nextStatus: UserStatus = target.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
    setError(null);
    const reason = String(data.get('lockReason') ?? '').trim();
    const updated = await updateAdminUserStatus(target.id, nextStatus, reason || undefined);
    setLoading(true);
    setRevision((value) => value + 1);
    notify(nextStatus === 'DISABLED'
      ? `Đã khóa tài khoản ${updated.displayName} (${updated.email}).`
      : `Đã mở khóa tài khoản ${updated.displayName} (${updated.email}).`);
  }

  return (
    <div className="section-stack">
      <div className="page-header banner-users tint-sky">
        <div>
          <h1 className="page-title">Quản lý người dùng</h1>
          <p className="page-subtitle">
            Tìm theo tên hoặc email, lọc và cập nhật trạng thái tài khoản.
          </p>
        </div>

        <button
          type="button"
          className="btn btn-secondary btn-sm"
          onClick={() => setRevision((value) => value + 1)}
          disabled={loading}
        >
          <RefreshCw size={15} />
          <span>Làm mới</span>
        </button>
      </div>

      <section className="card filter-bar-card" aria-label="Bộ lọc người dùng">
        <div className="filter-search-col">
          <div className="search-box">
            <Search size={16} className="search-box-icon" aria-hidden="true" />
            <input
              type="search"
              className="search-input"
              placeholder="Tìm theo tên hiển thị hoặc email..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              aria-label="Tìm người dùng"
            />
          </div>
        </div>

        <select
          className="form-input form-input-sm filter-select"
          value={roleFilter}
          onChange={(e) => setRoleFilter(e.target.value as UserRole | '')}
          aria-label="Lọc theo vai trò"
        >
          <option value="">Tất cả vai trò</option>
          <option value="STUDENT">Người học</option>
          <option value="ADMIN">Quản trị viên</option>
        </select>

        <select
          className="form-input form-input-sm filter-select"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as UserStatus | '')}
          aria-label="Lọc theo trạng thái"
        >
          <option value="">Tất cả trạng thái</option>
          <option value="ACTIVE">Đang hoạt động</option>
          <option value="DISABLED">Đã khóa</option>
        </select>
        {(search || roleFilter || statusFilter) && (
          <button type="button" className="btn btn-secondary btn-sm" onClick={() => {
            setSearch('');
            setRoleFilter('');
            setStatusFilter('');
          }}>Xóa bộ lọc</button>
        )}
      </section>

      {error ? <ErrorAlert message={error} /> : null}

      <section className="admin-table-card" aria-label="Danh sách tài khoản">
        <div className="admin-table-head">
          <h2 className="admin-table-title">Danh sách tài khoản{!loading && ` (${users.length})`}</h2>
        </div>

        {loading ? (
          <LoadingState label="Đang tải danh sách người dùng..." />
        ) : error && users.length === 0 ? null : users.length === 0 ? (
          <div style={{ padding: 24 }}>
            <EmptyState
              icon={<Users size={24} />}
              title="Không tìm thấy tài khoản phù hợp"
              description="Thử thay đổi từ khóa tìm kiếm hoặc bộ lọc vai trò/trạng thái."
            />
          </div>
        ) : (
          <div className="admin-table-scroll">
            <table className="admin-table">
              <thead>
                <tr>
                  <th>Người dùng</th>
                  <th>Vai trò</th>
                  <th>Xác thực email</th>
                  <th>Môn học / Lớp</th>
                  <th>Ngày tạo</th>
                  <th>Trạng thái</th>
                  <th>Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {users.map((item) => {
                  const isSelf = currentUser?.id === item.id;
                  return (
                    <tr key={item.id}>
                      <td data-label="Người dùng">
                        <div className="table-user-name">{item.displayName}</div>
                        <div className="table-user-email">{item.email}</div>
                      </td>
                      <td data-label="Vai trò">
                        <span
                          className={`pill ${item.role === 'ADMIN' ? 'pill-blue' : 'pill-neutral'}`}
                        >
                          {item.role === 'ADMIN' ? 'Quản trị viên' : 'Người học'}
                        </span>
                      </td>
                      <td data-label="Xác thực email">
                        <span
                          className={`pill ${item.emailVerified ? 'pill-success' : 'pill-warning'}`}
                        >
                          {item.emailVerified ? (
                            <>
                              <CheckCircle2 size={12} />
                              <span>Đã xác thực</span>
                            </>
                          ) : (
                            <>
                              <Clock size={12} />
                              <span>Chờ xác thực</span>
                            </>
                          )}
                        </span>
                      </td>
                      <td data-label="Môn học / Lớp" className="tabular-nums">
                        {item.courseCount} môn · {item.cohortCount} lớp
                      </td>
                      <td data-label="Ngày tạo" className="tabular-nums">{formatDate(item.createdAt)}</td>
                      <td data-label="Trạng thái">
                        <span
                          className={`pill ${item.status === 'ACTIVE' ? 'pill-success' : 'pill-danger'}`}
                        >
                          {item.status === 'ACTIVE' ? 'Đang hoạt động' : 'Đã khóa'}
                        </span>
                      </td>
                      <td data-label="Thao tác" style={{ textAlign: 'right' }}>
                        {isSelf ? (
                          <span className="pill pill-neutral">Tài khoản hiện tại</span>
                        ) : (
                          <button
                            type="button"
                            className={`btn btn-sm ${item.status === 'ACTIVE' ? 'btn-danger-outline' : 'btn-secondary'}`}
                            aria-haspopup="dialog"
                            onClick={() => setConfirmId(item.id)}
                          >
                            {item.status === 'ACTIVE' ? <Lock size={14} /> : <Unlock size={14} />}
                            <span>{item.status === 'ACTIVE' ? 'Khóa' : 'Mở khóa'}</span>
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
      {targetUser && (
        <ConfirmDialog
          title={locking ? 'Khóa tài khoản?' : 'Mở khóa tài khoản?'}
          description={<><strong>{targetUser.email}</strong> {locking
            ? 'sẽ không thể đăng nhập hoặc truy cập dữ liệu khi bị khóa.'
            : 'sẽ có thể đăng nhập và sử dụng tài khoản trở lại.'}</>}
          danger={locking}
          confirmLabel={locking ? 'Khóa tài khoản' : 'Mở khóa'}
          onClose={() => setConfirmId(null)}
          onConfirm={(data) => handleToggleStatus(targetUser, data)}
        >
          {locking ? (
            <label className="form-field">
              <span className="form-label">Lý do khóa (tùy chọn)</span>
              <textarea className="form-input lock-reason" name="lockReason" rows={3}
                maxLength={500} placeholder="Nhập lý do khóa tài khoản…"
                aria-describedby="lock-reason-hint" />
              <span className="field-hint" id="lock-reason-hint">
                Tối đa 500 ký tự. Chỉ quản trị viên xem được.
              </span>
            </label>
          ) : (
            <div className="form-field">
              <span className="form-label">Lý do khóa hiện tại</span>
              <p className="lock-reason-note">{targetUser.lockReason || 'Không có lý do được ghi lại.'}</p>
              {targetUser.lockReason && <span className="field-hint">Lý do sẽ được xóa khi mở khóa.</span>}
            </div>
          )}
        </ConfirmDialog>
      )}
    </div>
  );
}
