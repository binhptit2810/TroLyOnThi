import { Clock, RefreshCw } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { LoadingState } from '../../../shared/components/States';
import { fetchAdminOverview } from '../api/adminApi';
import type { AdminOverview } from '../types';

export function AdminDashboardPage() {
  const [overview, setOverview] = useState<AdminOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadOverview = useCallback(async (signal?: AbortSignal) => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchAdminOverview(signal);
      setOverview(data);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setError(
        err instanceof ApiError
          ? err.message
          : 'Không thể tải số liệu tổng quan quản trị. Vui lòng thử lại.',
      );
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadOverview(controller.signal);
    return () => controller.abort();
  }, [loadOverview]);

  return (
    <div className="section-stack">
      <div className="page-header">
        <div>
          <h1 className="page-title">Tổng quan quản trị</h1>
          <p className="page-subtitle">
            Theo dõi hoạt động hệ thống, số tài khoản người học và tình trạng các phân hệ ôn thi.
          </p>
        </div>

        <button
          type="button"
          className="btn btn-secondary btn-sm"
          onClick={() => void loadOverview()}
          disabled={loading}
        >
          <RefreshCw size={15} />
          <span>Làm mới</span>
        </button>
      </div>

      {loading ? (
        <LoadingState label="Đang tải thống kê hệ thống..." />
      ) : error || !overview ? (
        <ErrorAlert
          message={error ?? 'Không có dữ liệu tổng quan.'}
          action={
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => void loadOverview()}
            >
              <RefreshCw size={14} />
              <span>Thử lại</span>
            </button>
          }
        />
      ) : (
        <>
          <section className="admin-kpi-grid" aria-label="Thống kê hệ thống">
            <article className="admin-kpi-card">
              <span className="admin-kpi-label">Số người học</span>
              <span className="admin-kpi-value" data-testid="total-student-accounts">
                {overview.totalStudentAccounts}
              </span>
              <Link to="/admin/users" className="admin-kpi-sub" style={{ color: '#2563eb' }}>
                Đang hoạt động: {overview.activeStudentAccounts} · Quản lý →
              </Link>
            </article>

            <article className="admin-kpi-card">
              <span className="admin-kpi-label">Môn học &amp; Chương</span>
              <span className="admin-kpi-value">{overview.totalCourses}</span>
              <span className="admin-kpi-sub">
                {overview.totalChapters} chương học phần đã tạo
              </span>
            </article>

            <article className="admin-kpi-card">
              <span className="admin-kpi-label">Lớp học phần</span>
              <span className="admin-kpi-value">{overview.totalCohorts}</span>
              <span className="admin-kpi-sub">
                Quản trị viên hiện có: {overview.totalAdminAccounts}
              </span>
            </article>

            <article className="admin-kpi-card">
              <span className="admin-kpi-label">Báo lỗi đang chờ xử lý</span>
              <span className="admin-kpi-value danger">0</span>
              <Link to="/admin/reports" className="admin-kpi-sub" style={{ color: '#2563eb' }}>
                Sắp ra mắt →
              </Link>
            </article>
          </section>

          <section className="admin-table-card" aria-label="Câu hỏi được báo lỗi gần đây">
            <div className="admin-table-head">
              <h2 className="admin-table-title">Câu hỏi được báo lỗi gần đây</h2>
              <Link
                to="/admin/reports"
                style={{ fontSize: 14, fontWeight: 600, color: '#2563eb' }}
              >
                Mở trang xử lý báo lỗi
              </Link>
            </div>

            <div className="admin-table-scroll">
              <table className="admin-table">
                <thead>
                  <tr>
                    <th>Câu hỏi</th>
                    <th>Bộ đề</th>
                    <th>Lý do</th>
                    <th>Trạng thái</th>
                    <th>Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <td colSpan={5} className="admin-table-empty">
                      <div
                        style={{
                          display: 'flex',
                          flexDirection: 'column',
                          alignItems: 'center',
                          gap: 8,
                        }}
                      >
                        <span className="pill pill-blue">
                          <Clock size={13} />
                          <span>Sắp ra mắt</span>
                        </span>
                        <div style={{ fontWeight: 600, color: '#0f172a', fontSize: 15 }}>
                          Chưa có báo lỗi nào — Phân hệ kho câu hỏi &amp; báo lỗi đang được triển
                          khai
                        </div>
                        <div style={{ color: '#64748b', maxWidth: 520, fontSize: 13.5 }}>
                          Bản nền hiện tại hiển thị số liệu thực từ MySQL cho tài khoản người học,
                          môn học và chương. Các bảng duyệt câu hỏi và xử lý báo lỗi sẽ được nối
                          dữ liệu ở giai đoạn tiếp theo.
                        </div>
                      </div>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
        </>
      )}
    </div>
  );
}
