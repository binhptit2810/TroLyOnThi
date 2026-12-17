import { useToast } from './ToastProvider';
import {
  BadgeCheck,
  FileCheck2,
  Flag,
  LayoutGrid,
  LogOut,
  ShieldCheck,
  Users,
} from 'lucide-react';
import { useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../../features/auth/context/AuthContext';

const ADMIN_NAV = [
  { to: '/admin', label: 'Tổng quan', icon: LayoutGrid, end: true, soon: false },
  { to: '/admin/users', label: 'Người dùng', icon: Users, end: false, soon: false },
  { to: '/admin/review', label: 'Duyệt câu hỏi', icon: FileCheck2, end: false, soon: true },
  { to: '/admin/reports', label: 'Xử lý báo lỗi', icon: Flag, end: false, soon: true },
] as const;

export function AdminLayout() {
  const notify = useToast();
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [loggingOut, setLoggingOut] = useState(false);

  async function handleLogout() {
    setLoggingOut(true);
    try {
      await logout();
      notify('Bạn đã đăng xuất.');
      navigate('/admin/login', { replace: true });
    } finally {
      setLoggingOut(false);
    }
  }

  return (
    <div className="app-shell admin-shell">
      <header className="topbar">
        <div className="topbar-inner">
          <Link to="/admin" className="brand-link">
            <span className="brand-mark" aria-hidden="true">
              <ShieldCheck size={20} />
            </span>
            <span>Quản trị ôn thi</span>
          </Link>

          <nav className="nav-links" aria-label="Điều hướng quản trị">
            {ADMIN_NAV.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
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
              <span className="topbar-user-pill" title={user.email}>
                <BadgeCheck size={15} className="topbar-user-icon" aria-hidden="true" />
                <span>{user.displayName} · Quản trị</span>
              </span>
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
