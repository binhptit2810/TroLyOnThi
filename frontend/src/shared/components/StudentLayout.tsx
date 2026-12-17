import { useToast } from './ToastProvider';
import {
  AlertCircle,
  BookOpen,
  FolderOpen,
  Plus,
  History,
  LayoutGrid,
  LogOut,
  TrendingUp,
  Users,
} from 'lucide-react';
import { useRef, useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useCohorts } from '../../features/cohorts/useCohorts';
import { useAuth } from '../../features/auth/context/AuthContext';

const STUDENT_NAV = [
  { to: '/overview', label: 'Tổng quan', icon: LayoutGrid, soon: false },
  { to: '/courses', label: 'Môn học', icon: BookOpen, soon: false },
  { to: '/question-bank', label: 'Kho đề', icon: FolderOpen, soon: true },
  { to: '/mistakes', label: 'Sổ câu sai', icon: AlertCircle, soon: true },
  { to: '/study-together', label: 'Ôn tập chung', icon: Users, soon: false },
  { to: '/progress', label: 'Tiến độ', icon: TrendingUp, soon: true },
  { to: '/history', label: 'Lịch sử', icon: History, soon: true },
] as const;

export function StudentLayout() {
  const notify = useToast();
  const { user, logout } = useAuth();
  const classes = useCohorts();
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
      <header className="topbar">
        <div className="topbar-inner">
          <Link to="/overview" className="brand-link">
            <img width="34" height="34" src="/hoc-vui/brand.svg" alt="" />
            <span>Trợ lý ôn thi</span>
          </Link>

          <nav className="nav-links" aria-label="Điều hướng người học">
            {STUDENT_NAV.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
                  title={item.soon ? `${item.label} (Sắp ra mắt)` : item.label}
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

          <Link className="rail-note" to="/mock-exam">
            <strong>Thi thử bấm giờ</strong>
            <span>Sắp ra mắt</span>
          </Link>
          <div className="topbar-right">
            {user ? (
              <NavLink
                to="/account"
                className={({ isActive }) =>
                  `topbar-user-pill topbar-user-link${isActive ? ' active' : ''}`
                }
                title={`Tài khoản & Bảo mật (${user.email})`}
              >
                {user.avatarUrl ? (
                  <img
                    src={user.avatarUrl}
                    alt=""
                    className="topbar-user-avatar"
                    referrerPolicy="no-referrer"
                  />
                ) : (
                  <b className="profile-initials" aria-hidden="true">
                    {user.displayName.trim().split(/\s+/).slice(-2).map(word => word[0]).join('').toUpperCase()}
                  </b>
                )}
                <span>{user.displayName}</span>
              </NavLink>
            ) : null}
            <button
              type="button"
              className="logout-btn"
              onClick={() => {
                if (beforeLogout.current) beforeLogout.current(handleLogout);
                else void handleLogout();
              }}
              disabled={loggingOut}
            >
              {loggingOut ? (
                <span className="spinner spinner-sm" aria-hidden="true" />
              ) : (
                <LogOut size={17} />
              )}
              <span>Đăng xuất</span>
            </button>
          </div>
        </div>
      </header>

      <main className="main-container">
        <Outlet context={{ ...classes, beforeLogout }} />
      </main>
    </div>
  );
}
