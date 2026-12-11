import { BookOpen, GraduationCap, LogOut, ShieldCheck } from 'lucide-react';
import { useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../../features/auth/context/AuthContext';

export function AppLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [loggingOut, setLoggingOut] = useState(false);

  const initials = (user?.displayName ?? 'U')
    .trim()
    .split(/\s+/)
    .slice(-2)
    .map((part) => part[0]?.toUpperCase() ?? '')
    .join('');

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
          <div style={{ display: 'flex', alignItems: 'center', gap: 20 }}>
            <Link to="/courses" className="brand-link">
              <span className="brand-mark">
                <GraduationCap size={19} />
              </span>
              <span>TroLyOnThi</span>
              <span className="brand-sub">CohortPrep</span>
            </Link>

            <nav className="nav-links" aria-label="Điều hướng chính">
              <NavLink
                to="/courses"
                className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
              >
                <BookOpen size={16} />
                <span>Môn học</span>
              </NavLink>

              {user?.role === 'ADMIN' ? (
                <NavLink
                  to="/admin"
                  className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
                >
                  <ShieldCheck size={16} />
                  <span>Quản trị</span>
                </NavLink>
              ) : null}
            </nav>
          </div>

          <div className="topbar-right">
            {user ? (
              <div className="user-pill" title={user.email}>
                <span className="user-avatar" aria-hidden="true">
                  {initials || 'SV'}
                </span>
                <div className="user-meta">
                  <span className="user-name">{user.displayName}</span>
                  <span className="user-role">
                    {user.role === 'ADMIN' ? 'Quản trị viên' : 'Sinh viên'}
                  </span>
                </div>
              </div>
            ) : null}

            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={handleLogout}
              disabled={loggingOut}
            >
              {loggingOut ? (
                <span className="spinner spinner-sm" aria-hidden="true" />
              ) : (
                <LogOut size={15} />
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
