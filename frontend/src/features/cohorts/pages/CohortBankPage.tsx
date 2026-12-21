import { QuizLibrary } from '../../quizzes/QuizLibrary';
import { Link, useSearchParams } from 'react-router-dom';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { ComingSoonPage } from '../../../shared/components/ComingSoonPage';
import { LoadingState } from '../../../shared/components/States';
import { useStudentCohorts } from '../useCohorts';

export function CohortBankPage() {
  const [params, setParams] = useSearchParams();
  const id = params.get('cohortId');
  const { cohorts, loading, error, loadCohorts } = useStudentCohorts();
  const selected = cohorts.find((item) => String(item.id) === id);

  if (id === null && params.get('tab') !== 'classes') return <QuizLibrary />;
  if (loading) return <LoadingState label="Đang kiểm tra lớp học phần..." />;
  if (error) return (
    <div className="section-stack">
      <ErrorAlert message={error} />
      <button className="btn btn-secondary" onClick={() => void loadCohorts()}>Thử lại</button>
    </div>
  );

  return (
    <div className="section-stack">
      <div><Link to="/question-bank" className="btn btn-secondary btn-sm">Kho đề cá nhân</Link></div>
      {id !== null && !selected && (
        <ErrorAlert message="Lớp không tồn tại hoặc bạn không còn là thành viên." />
      )}
      {cohorts.length > 0 && (
        <section className="card filter-bar-card">
          <label htmlFor="bank-cohort" className="form-label">Lớp học phần</label>
          <select id="bank-cohort" className="form-input filter-select"
            value={selected?.id ?? ''}
            onChange={(e) => setParams(e.target.value ? { cohortId: e.target.value } : { tab: 'classes' })}>
            <option value="">Chọn lớp học phần</option>
            {cohorts.map((item) => (
              <option key={item.id} value={item.id}>{item.name} · {item.subjectName}</option>
            ))}
          </select>
          <Link to="/study-together#tham-gia" className="btn btn-secondary">Tham gia lớp</Link>
        </section>
      )}
      <ComingSoonPage
        title="Kho đề lớp"
        subtitle={selected ? `${selected.name} · ${selected.subjectName} · ${selected.memberCount} thành viên` : 'Chọn hoặc tham gia lớp học phần để ôn tập cùng bạn bè.'}
        phaseNote="Khi kho đề mở, bạn sẽ có thể lọc theo bài học và luyện tập với các bộ đề đã duyệt của lớp."
        backTo={selected ? `/study-together#lop-${selected.id}` : '/study-together'}
        backLabel={selected ? 'Quay về lớp đã chọn' : 'Quản lý lớp học phần'}
      />
    </div>
  );
}
