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
  const [updatingId, setUpdatingId] = useState<number | null>(null);

  const loadUsers = useCallback(
    async (signal?: AbortSignal) => {
      setLoading(true);
      setError(null);
      try {
        const items = await fetchAdminUsers(
          { search, role: roleFilter, status: statusFilter },
          signal,
        );
        setUsers(items);
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') return;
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
    const controller = new AbortController();
    const timer = window.setTimeout(() => {
      void loadUsers(controller.signal);
    }, 150);
    return () => {
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [loadUsers]);

  async function handleToggleStatus(target: AdminUserSummary) {
    const nextStatus: UserStatus = target.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
    setUpdatingId(target.id);
    setError(null);
    try {
      const updated = await updateAdminUserStatus(target.id, nextStatus);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      notify(
        nextStatus === 'DISABLED'
          ? `Đã khóa tài khoản ${updated.displayName} (${updated.email}).`
          : `Đã mở khóa tài khoản ${updated.displayName} (${updated.email}).`,
      );
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Không thể cập nhật trạng thái tài khoản. Vui lòng thử lại.',
      );
    } finally {
      setUpdatingId(null);
    }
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
          onClick={() => void loadUsers()}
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
          <option value="STUDENT">Người học (STUDENT)</option>
          <option value="ADMIN">Quản trị viên (ADMIN)</option>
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
      </section>

      {error ? <ErrorAlert message={error} /> : null}

      <section className="admin-table-card" aria-label="Danh sách tài khoản">
        <div className="admin-table-head">
          <h2 className="admin-table-title">Danh sách tài khoản ({users.length})</h2>
        </div>

        {loading ? (
          <LoadingState label="Đang tải danh sách người dùng..." />
        ) : users.length === 0 ? (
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
                  const isBusy = updatingId === item.id;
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
                            disabled={isBusy}
                            onClick={() => void handleToggleStatus(item)}
                          >
                            {isBusy ? (
                              <span className="spinner spinner-sm" aria-hidden="true" />
                            ) : item.status === 'ACTIVE' ? (
                              <Lock size={14} />
                            ) : (
                              <Unlock size={14} />
                            )}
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
    </div>
  );
}
