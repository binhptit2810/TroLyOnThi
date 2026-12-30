import {
  ArrowRight, ArrowUpRight, BookOpen, FileText, GraduationCap, Layers, Plus, RefreshCw,
  Sparkles, Users,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { LoadingState } from '../../../shared/components/States';
import { useAuth } from '../../auth/context/AuthContext';
import { useStudentCohorts } from '../../cohorts/useCohorts';
import { listCourses } from '../../courses/api/coursesApi';
import type { CourseSummary } from '../../courses/types';
import { useStudyStreak } from '../../progress/useStudyStreak';
import { StudyStreakCard } from '../StudyStreakCard';

const courseIcons = [BookOpen, FileText, GraduationCap];

export function OverviewPage() {
  const { user } = useAuth();
  const classes = useStudentCohorts();
  const progress = useStudyStreak();
  const [courses, setCourses] = useState<CourseSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadCourses = useCallback(async (signal?: AbortSignal) => {
    setLoading(true);
    setError(null);
    try {
      const items = await listCourses(signal);
      if (!signal?.aborted) setCourses(items);
    } catch (err) {
      if (!signal?.aborted) {
        setError(err instanceof ApiError ? err.message : 'Không thể tải danh sách môn học.');
      }
    } finally {
      if (!signal?.aborted) setLoading(false);
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadCourses(controller.signal);
    return () => controller.abort();
  }, [loadCourses]);

  function refresh() {
    void loadCourses();
    void classes.loadCohorts();
    progress.refresh();
  }

  const featured = courses[0];
  const totalChapters = courses.reduce((sum, course) => sum + course.chapterCount, 0);
  const name = user?.displayName.trim().split(/\s+/).slice(-2).join(' ');

  return (
    <div className="study-home">
      <div className="study-heading">
        <h1 className="page-title">Chào {name || 'bạn'}!</h1>
        <div className="panel-head-actions">
          <button className="btn btn-secondary" onClick={refresh} disabled={loading || classes.loading}
            title="Làm mới" aria-label="Làm mới">
            <RefreshCw size={17} />
          </button>
          <Link className="btn btn-secondary" to="/courses"><Plus size={18} />Môn học</Link>
          <Link className="btn btn-ai" to="/create-quiz">
            <Sparkles size={18} /> Tạo đề bằng AI
          </Link>
        </div>
      </div>

      {loading ? <LoadingState label="Đang tải môn học…" /> : error ? (
        <ErrorAlert message={error} action={<button className="btn btn-secondary" onClick={refresh}>Thử lại</button>} />
      ) : (
        <section className="study-hero">
          <div>
            <strong><BookOpen size={19} />{featured ? 'Tiếp tục ôn tập' : 'Bắt đầu ôn tập'}</strong>
            <h2>{featured?.name ?? 'Học từng bài, vững từng môn.'}</h2>
            <p>{featured
              ? featured.chapterCount ? `${featured.sessionCount} buổi · ${featured.chapterCount} bài học · Chọn bài bạn muốn ôn hôm nay.` : featured.sessionCount ? 'Tạo bài học đầu tiên trong buổi học của bạn.' : 'Thêm buổi học rồi tạo bài học đầu tiên.'
              : 'Tạo môn học đầu tiên hoặc tham gia lớp bằng mã mời.'}</p>
            <div className="panel-head-actions">
              <Link className="btn btn-primary" to={featured ? `/courses/${featured.id}` : '/courses'}>
                {featured ? 'Mở môn học' : 'Thêm môn học'} <ArrowRight size={18} />
              </Link>
              <Link className="btn btn-secondary" to="/study-together#tham-gia">Tham gia lớp</Link>
            </div>
          </div>
          <img src="/hoc-vui/mascot.svg" alt="" />
        </section>
      )}

      <StudyStreakCard {...progress} />

      {!loading && !error && (
        <>
          <div className="study-stats">
            <Link to="/courses"><BookOpen size={19} />{courses.length} môn học</Link>
            <Link to="/courses"><Layers size={19} />{totalChapters} bài học</Link>
            <Link to="/study-together"><Users size={19} />
              {classes.loading || classes.error ? 'Lớp học phần' : `${classes.cohorts.length} lớp học phần`}
            </Link>
          </div>

          {featured && (
            <section>
              <div className="card-section-head">
                <h2>Môn học của bạn</h2>
                <Link to="/courses">Tất cả môn →</Link>
              </div>
              <div className="study-tiles">
                {courses.slice(0, 3).map((course, index) => {
                  const Icon = courseIcons[index];
                  return (
                    <Link key={course.id} to={`/courses/${course.id}`}>
                      <Icon size={27} />
                      <span>{course.name}<small>{course.sessionCount} buổi · {course.chapterCount} bài học</small></span>
                      <ArrowUpRight size={19} />
                    </Link>
                  );
                })}
              </div>
            </section>
          )}
        </>
      )}

      <div className="study-bottom">
        <section className="card">
          <div className="card-section-head">
            <h2>Lớp học phần</h2>
            <Link to="/study-together">Xem tất cả →</Link>
          </div>
          {classes.loading ? <LoadingState label="Đang tải lớp…" /> : classes.error ? (
            <ErrorAlert message={classes.error} />
          ) : classes.cohorts.length ? classes.cohorts.slice(0, 3).map(group => (
            <Link className="study-group" key={group.id} to={`/study-together#lop-${group.id}`}>
              <Users size={20} />
              <span>{group.name}<small>{group.subjectName} · {group.memberCount} thành viên</small></span>
              <ArrowUpRight size={18} />
            </Link>
          )) : <p>Bạn chưa tham gia lớp nào. Nhập mã mời hoặc tạo lớp để học cùng bạn bè.</p>}
        </section>
        <aside className="study-note">
          <strong><FileText size={18} /> Gợi ý hôm nay</strong>
          <h2>{classes.cohorts.length ? 'Ôn tập cùng lớp' : 'Rủ bạn học cùng'}</h2>
          <p>Chia sẻ mã mời để bạn bè cùng tham gia lớp học phần của bạn.</p>
          <Link className="btn btn-secondary" to="/study-together">Mở lớp học phần <ArrowUpRight size={17} /></Link>
        </aside>
      </div>
    </div>
  );
}
