import {
  AlertCircle,
  BookOpen,
  FolderOpen,
  GraduationCap,
  History,
  LayoutGrid,
  LogOut,
  TrendingUp,
  User,
  Users,
} from 'lucide-react';
import { useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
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
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [loggingOut, setLoggingOut] = useState(false);

  async function handleLogout() {
    setLoggingOut(true);
    try {
      await logout();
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
            <span className="brand-mark" aria-hidden="true">
              <GraduationCap size={20} />
            </span>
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
                  <User size={15} className="topbar-user-icon" aria-hidden="true" />
                )}
                <span>{user.displayName}</span>
              </NavLink>
            ) : null}
            <button
              type="button"
              className="logout-btn"
              onClick={handleLogout}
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
        <Outlet />
      </main>
    </div>
  );
}
