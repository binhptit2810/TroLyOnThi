import {
  ArrowRight,
  BookOpen,
  Layers,
  Plus,
  RefreshCw,
  Users,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import { listMyCohorts } from '../../cohorts/api/cohortsApi';
import type { CohortSummary } from '../../cohorts/types';
import { listCourses } from '../../courses/api/coursesApi';
import type { CourseSummary } from '../../courses/types';

export function OverviewPage() {
  const [courses, setCourses] = useState<CourseSummary[]>([]);
  const [cohorts, setCohorts] = useState<CohortSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async (signal?: AbortSignal) => {
    setLoading(true);
    setError(null);
    try {
      const [courseItems, cohortItems] = await Promise.all([
        listCourses(signal),
        listMyCohorts(signal),
      ]);
      setCourses(courseItems);
      setCohorts(cohortItems);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setError(
        err instanceof ApiError
          ? err.message
          : 'Không thể tải dữ liệu tổng quan ôn tập. Vui lòng thử lại.',
      );
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadData(controller.signal);
    return () => controller.abort();
  }, [loadData]);

  const totalChapters = courses.reduce((sum, c) => sum + c.chapterCount, 0);

  return (
    <div className="section-stack">
      <div className="page-header">
        <div>
          <h1 className="page-title">Tổng quan ôn tập</h1>
          <p className="page-subtitle">
            Theo dõi môn học cá nhân, chương học phần và các lớp học phần bạn đang tham gia.
          </p>
        </div>

        <div className="panel-head-actions">
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => void loadData()}
            disabled={loading}
          >
            <RefreshCw size={15} />
            <span>Làm mới</span>
          </button>
          <Link to="/courses" className="btn btn-primary">
            <Plus size={18} />
            <span>Quản lý môn học</span>
          </Link>
        </div>
      </div>

      {loading ? (
        <LoadingState label="Đang tải tổng quan ôn tập..." />
      ) : error ? (
        <ErrorAlert
          message={error}
          action={
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => void loadData()}
            >
              <RefreshCw size={14} />
              <span>Thử lại</span>
            </button>
          }
        />
      ) : courses.length === 0 && cohorts.length === 0 ? (
        <EmptyState
          icon={<BookOpen size={24} />}
          title="Chào mừng bạn đến với Trợ lý ôn thi"
          description="Tài khoản mới của bạn chưa có môn học hay lớp học phần nào. Hãy thêm môn học đầu tiên hoặc nhập mã tham gia lớp để bắt đầu."
          action={
            <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', justifyContent: 'center' }}>
              <Link to="/courses" className="btn btn-primary">
                <Plus size={16} />
                <span>Thêm môn học</span>
              </Link>
              <Link to="/study-together" className="btn btn-secondary">
                <Users size={16} />
                <span>Tham gia lớp học phần</span>
              </Link>
            </div>
          }
        />
      ) : (
        <>
          <section className="overview-kpi-grid" aria-label="Chỉ số ôn tập">
            <Link to="/courses" className="overview-kpi-card">
              <div className="overview-kpi-top">
                <span className="overview-kpi-label">Môn đang học</span>
                <span className="overview-kpi-icon blue" aria-hidden="true">
                  <BookOpen size={19} />
                </span>
              </div>
              <div className="overview-kpi-bottom">
                <span className="overview-kpi-value">{courses.length}</span>
                <span className="overview-kpi-link">
                  Xem danh sách <ArrowRight size={14} />
                </span>
              </div>
            </Link>

            <Link to="/courses" className="overview-kpi-card">
              <div className="overview-kpi-top">
                <span className="overview-kpi-label">Tổng số chương</span>
                <span className="overview-kpi-icon green" aria-hidden="true">
                  <Layers size={19} />
                </span>
              </div>
              <div className="overview-kpi-bottom">
                <span className="overview-kpi-value">{totalChapters}</span>
                <span className="overview-kpi-link">
                  Mở chương học <ArrowRight size={14} />
                </span>
              </div>
            </Link>

            <Link to="/study-together" className="overview-kpi-card">
              <div className="overview-kpi-top">
                <span className="overview-kpi-label">Lớp học phần</span>
                <span className="overview-kpi-icon blue" aria-hidden="true">
                  <Users size={19} />
                </span>
              </div>
              <div className="overview-kpi-bottom">
                <span className="overview-kpi-value">{cohorts.length}</span>
                <span className="overview-kpi-link">
                  Mở lớp học phần <ArrowRight size={14} />
                </span>
              </div>
            </Link>
          </section>

          <div className="overview-two-col">
            <section className="card section-card-stack">
              <div className="card-section-head">
                <h2 className="card-section-title">Tiếp tục ôn tập</h2>
                <Link to="/courses" className="card-section-link">
                  Xem tất cả môn
                </Link>
              </div>

              {courses.length === 0 ? (
                <div className="sub-empty-box">
                  <p>Bạn chưa tạo môn học cá nhân nào.</p>
                  <Link to="/courses" className="btn btn-primary btn-sm">
                    <Plus size={15} />
                    <span>Thêm môn học</span>
                  </Link>
                </div>
              ) : (
                <div className="overview-list">
                  {courses.slice(0, 5).map((course) => (
                    <Link
                      key={course.id}
                      to={`/courses/${course.id}`}
                      className="overview-row-item"
                    >
                      <div>
                        <div className="overview-row-title">{course.name}</div>
                        <div className="overview-row-sub">
                          {course.chapterCount} chương học phần
                        </div>
                      </div>
                      <span className="pill pill-blue">Mở môn →</span>
                    </Link>
                  ))}
                </div>
              )}
            </section>

            <section className="card section-card-stack">
              <div className="card-section-head">
                <h2 className="card-section-title">Lớp học phần gần đây</h2>
                <Link to="/study-together" className="card-section-link">
                  Quản lý lớp
                </Link>
              </div>

              {cohorts.length === 0 ? (
                <div className="sub-empty-box">
                  <p>Bạn chưa tham gia lớp học phần nào. Nhập mã mời để học cùng nhóm!</p>
                  <Link to="/study-together" className="btn btn-secondary btn-sm">
                    <Users size={15} />
                    <span>Tham gia / Tạo lớp</span>
                  </Link>
                </div>
              ) : (
                <div className="overview-list">
                  {cohorts.slice(0, 5).map((cohort) => (
                    <Link
                      key={cohort.id}
                      to="/study-together"
                      className="overview-row-item"
                    >
                      <div>
                        <div className="overview-row-title">{cohort.name}</div>
                        <div className="overview-row-sub">
                          {cohort.subjectName} · {cohort.memberCount} thành viên · Mã{' '}
                          <code>{cohort.joinCode}</code>
                        </div>
                      </div>
                      <span
                        className={`pill ${cohort.memberRole === 'OWNER' ? 'pill-blue' : 'pill-neutral'}`}
                      >
                        {cohort.memberRole === 'OWNER' ? 'Quản trị lớp' : 'Thành viên'}
                      </span>
                    </Link>
                  ))}
                </div>
              )}
            </section>
          </div>
        </>
      )}
    </div>
  );
}
