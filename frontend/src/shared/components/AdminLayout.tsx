import { AppSidebar } from './AppSidebar';
import { useToast } from './ToastProvider';
import {
  FileCheck2,
  Flag,
  LayoutGrid,
  Users,
} from 'lucide-react';
import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../../features/auth/context/AuthContext';

const ADMIN_NAV = [
  { to: '/admin', label: 'Tổng quan', icon: LayoutGrid, end: true, soon: false },
  { to: '/admin/users', label: 'Người dùng', icon: Users, end: false, soon: false },
  { to: '/admin/review', label: 'Duyệt câu hỏi', icon: FileCheck2, end: false, soon: true },
  { to: '/admin/reports', label: 'Xử lý báo lỗi', icon: Flag, end: false, soon: true },
] as const;

export function AdminLayout() {
  const notify = useToast();
  const { logout } = useAuth();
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
      <AppSidebar admin loggingOut={loggingOut} onLogout={handleLogout}>
        <nav className="nav-links" aria-label="Điều hướng quản trị">
          {ADMIN_NAV.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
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

      </AppSidebar>

      <main id="main-content" tabIndex={-1} className="main-container">
        <Outlet />
      </main>
    </div>
  );
}
