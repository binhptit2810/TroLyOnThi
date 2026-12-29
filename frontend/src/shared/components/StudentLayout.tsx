import { AppSidebar } from './AppSidebar';
import { PetProvider } from '../../features/pets/PetProvider';
import { useToast } from './ToastProvider';
import {
  AlertCircle,
  BookOpen,
  Sparkles,
  FolderOpen,
  Plus,
  History,
  LayoutGrid,
  Timer,
  TrendingUp,
  Users,
} from 'lucide-react';
import { useRef, useState } from 'react';
import { Link, NavLink, Outlet, useMatch, useNavigate } from 'react-router-dom';
import { useCohorts } from '../../features/cohorts/useCohorts';
import { useAuth } from '../../features/auth/context/AuthContext';

const STUDENT_NAV = [
  { to: '/overview', label: 'Tổng quan', icon: LayoutGrid, soon: false },
  { to: '/courses', label: 'Môn học', icon: BookOpen, soon: false },
  { to: '/create-quiz', label: 'Tạo đề AI', icon: Sparkles, soon: false },
  { to: '/question-bank', label: 'Kho đề', icon: FolderOpen, soon: false },
  { to: '/mistakes', label: 'Sổ câu sai', icon: AlertCircle, soon: true },
  { to: '/study-together', label: 'Ôn tập chung', icon: Users, soon: false },
  { to: '/progress', label: 'Tiến độ', icon: TrendingUp, soon: true },
  { to: '/history', label: 'Lịch sử', icon: History, soon: false },
] as const;

export function StudentLayout() {
  const notify = useToast();
  const { logout } = useAuth();
  const classes = useCohorts();
  const practicing = useMatch('/quizzes/:id/practice');
  const navigate = useNavigate();
  const beforeLogout = useRef<((proceed: () => void) => void) | null>(null);
  const [loggingOut, setLoggingOut] = useState(false);

  async function handleLogout() {
    setLoggingOut(true);
    try {
      await logout();
      notify('Bạn đã đăng xuất.');
      navigate('/login', { replace: true });
    } finally {
      setLoggingOut(false);
    }
  }

  return (
    <div className="app-shell">
      <AppSidebar loggingOut={loggingOut} onLogout={() => {
        if (beforeLogout.current) beforeLogout.current(handleLogout);
        else void handleLogout();
      }}>
        <nav className="nav-links" aria-label="Điều hướng người học">
          {STUDENT_NAV.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                className={({ isActive }) => `nav-link${isActive || (item.to === '/question-bank' && practicing) ? ' active' : ''}`}
                aria-label={item.label}
                data-rail-tip={item.soon ? `${item.label} (Sắp ra mắt)` : item.label}
                title={item.soon ? 'Sắp ra mắt' : undefined}
              >
                <Icon size={17} />
                <span>{item.label}</span>
              </NavLink>
            );
          })}
        </nav>

        <section className="rail-classes" aria-label="Lớp học phần">
          <Link to="/study-together#tham-gia" className="rail-heading">
            Lớp học phần <Plus size={18} />
          </Link>
          {classes.loading ? <span>Đang tải lớp…</span> : classes.error ? (
            <Link to="/study-together">Kiểm tra danh sách lớp</Link>
          ) : classes.cohorts.length ? classes.cohorts.slice(0, 2).map((group, index) => (
            <Link key={group.id} className="rail-group" to={`/study-together#lop-${group.id}`}>
              <b>{String(index + 1).padStart(2, '0')}</b>
              <span>{group.name}<small>{group.memberCount} thành viên</small></span>
            </Link>
          )) : <Link to="/study-together#tham-gia">Tham gia lớp bằng mã mời</Link>}
        </section>

        <div className="rail-note">
          <NavLink to="/mock-exam" data-rail-tip="Thi thử bấm giờ" aria-label="Thi thử bấm giờ">
            <Timer size={20} />
            <strong>Thi thử bấm giờ</strong>
          </NavLink>
          <button type="button" disabled>Sắp ra mắt</button>
        </div>
      </AppSidebar>

      <PetProvider>
        <main id="main-content" tabIndex={-1} className="main-container">
          <Outlet context={{ ...classes, beforeLogout }} />
        </main>
      </PetProvider>
    </div>
  );
}
