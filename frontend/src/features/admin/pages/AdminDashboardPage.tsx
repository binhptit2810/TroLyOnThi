import { PasskeySettings } from '../PasskeySettings';
import { AuditLog } from '../AuditLog';
import { FileCheck2, RefreshCw } from 'lucide-react';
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
      <div className="page-header banner-dashboard tint-sun">
        <div>
          <h1 className="page-title">Tổng quan quản trị</h1>
          <p className="page-subtitle">
            Theo dõi số người học, môn học và lớp học phần.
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
              <Link to="/admin/users" className="admin-kpi-sub">
                Đang hoạt động: {overview.activeStudentAccounts} · Quản lý →
              </Link>
            </article>

            <article className="admin-kpi-card">
              <span className="admin-kpi-label">Môn học &amp; Bài học</span>
              <span className="admin-kpi-value">{overview.totalCourses}</span>
              <span className="admin-kpi-sub">
                {overview.totalChapters} bài học đã tạo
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
              <span className="admin-kpi-label">Báo lỗi cộng đồng chờ xử lý</span>
              <span className="admin-kpi-value danger">{overview.moderation.reports}</span>
              <Link to="/admin/reports" className="admin-kpi-sub">
                Xem báo lỗi →
              </Link>
            </article>
          </section>

          <Link to="/admin/review" className="btn btn-secondary">
            <FileCheck2 size={18} /> {overview.moderation.pending} đề cộng đồng chờ duyệt
          </Link>
          <section className="admin-table-card" aria-label="Câu hỏi được báo lỗi gần đây">
            <div className="admin-table-head">
              <h2 className="admin-table-title">Báo lỗi gần đây trong kho cộng đồng</h2>
              <Link
                to="/admin/reports"
                style={{ fontSize: 14, fontWeight: 600, color: '#2563eb' }}
              >
                Mở trang xử lý báo lỗi
              </Link>
            </div>

            {overview.moderation.recent.length ? overview.moderation.recent.map((report, index) =>
              <article className="moderation-recent" key={index}>
                <strong>{report.prompt}</strong>
                <p>{report.reason}</p>
                <small>{new Date(report.createdAt).toLocaleString('vi-VN')}</small>
              </article>) : <div className="admin-table-empty">Không có báo lỗi nào đang chờ xử lý.</div>}
          </section>
          <PasskeySettings />
          <AuditLog />
        </>
      )}
    </div>
  );
}
