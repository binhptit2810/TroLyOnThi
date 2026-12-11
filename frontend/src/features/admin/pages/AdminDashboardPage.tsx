import { BookOpen, Layers, RefreshCw, ShieldCheck, Users } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { LoadingState } from '../../../shared/components/States';
import { fetchAdminOverview } from '../api/adminApi';
import type { AdminOverview } from '../types';

const ROADMAP_ITEMS = [
  '1. Lớp học phần',
  '2. Kho câu hỏi',
  '3. Sinh đề AI',
  '4. Lượt làm bài',
  '5. Sổ câu sai',
  '6. Ôn tập chung',
];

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
      if (err instanceof DOMException && err.name === 'AbortError') {
        return;
      }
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
            Theo dõi số lượng tài khoản người học và mức độ sử dụng trên hệ thống TroLyOnThi.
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
          <div className="stats-grid">
            <article className="stat-card highlight">
              <div className="stat-top">
                <span className="stat-label">Tài khoản người học</span>
                <span className="course-icon-box" aria-hidden="true">
                  <Users size={18} />
                </span>
              </div>
              <div className="stat-value" data-testid="total-student-accounts">
                {overview.totalStudentAccounts}
              </div>
              <div className="stat-note">
                Đang hoạt động: {overview.activeStudentAccounts} tài khoản sinh viên
              </div>
            </article>

            <article className="stat-card">
              <div className="stat-top">
                <span className="stat-label">Môn học cá nhân</span>
                <span className="course-icon-box" aria-hidden="true">
                  <BookOpen size={18} />
                </span>
              </div>
              <div className="stat-value">{overview.totalCourses}</div>
              <div className="stat-note">Tổng số môn học sinh viên đã tạo</div>
            </article>

            <article className="stat-card">
              <div className="stat-top">
                <span className="stat-label">Chương kiến thức</span>
                <span className="course-icon-box" aria-hidden="true">
                  <Layers size={18} />
                </span>
              </div>
              <div className="stat-value">{overview.totalChapters}</div>
              <div className="stat-note">Tổng số chương thuộc các môn học</div>
            </article>

            <article className="stat-card">
              <div className="stat-top">
                <span className="stat-label">Tài khoản quản trị</span>
                <span className="course-icon-box" aria-hidden="true">
                  <ShieldCheck size={18} />
                </span>
              </div>
              <div className="stat-value">{overview.totalAdminAccounts}</div>
              <div className="stat-note">Tài khoản có vai trò ADMIN</div>
            </article>
          </div>

          <section className="card">
            <h2 style={{ margin: '0 0 6px', fontSize: 16, fontWeight: 700 }}>
              Lộ trình mở rộng TroLyOnThi
            </h2>
            <p className="page-subtitle" style={{ marginTop: 0 }}>
              Bản nền đã hoàn tất xác thực phiên, phân quyền vai trò và cấu trúc môn học — chương
              học trên MySQL 8.4. Các phân hệ tiếp theo sẽ mở rộng theo đúng thứ tự:
            </p>
            <div className="roadmap-steps">
              {ROADMAP_ITEMS.map((item) => (
                <span key={item} className="roadmap-chip">
                  {item}
                </span>
              ))}
            </div>
          </section>
        </>
      )}
    </div>
  );
}
