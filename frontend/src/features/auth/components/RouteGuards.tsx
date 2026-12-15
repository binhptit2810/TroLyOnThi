import { ShieldAlert } from 'lucide-react';
import { useState, type ReactNode } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import { useAuth } from '../context/AuthContext';

export function StudentProtectedRoute({ children }: { children: ReactNode }) {
  const { user, isLoading } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return (
      <div className="main-container">
        <LoadingState label="Đang xác thực phiên đăng nhập..." />
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }

  return <>{children}</>;
}

export function AdminProtectedRoute({ children }: { children: ReactNode }) {
  const { user, isLoading, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [switching, setSwitching] = useState(false);

  if (isLoading) {
    return (
      <div className="main-container">
        <LoadingState label="Đang kiểm tra phiên quản trị..." />
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/admin/login" replace state={{ from: location.pathname }} />;
  }

  if (user.role !== 'ADMIN') {
    async function handleSwitchToAdmin() {
      setSwitching(true);
      try {
        await logout();
        navigate('/admin/login', { replace: true });
      } finally {
        setSwitching(false);
      }
    }

    return (
      <div className="main-container">
        <EmptyState
          icon={<ShieldAlert size={24} />}
          title="Không có quyền truy cập khu vực quản trị"
          description="Bạn đang đăng nhập bằng tài khoản người học (STUDENT). Để vào khu vực quản trị, hãy đăng xuất và đăng nhập bằng tài khoản ADMIN."
          action={
            <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', justifyContent: 'center' }}>
              <Link to="/courses" className="btn btn-secondary">
                Quay về Môn học
              </Link>
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => void handleSwitchToAdmin()}
                disabled={switching}
              >
                {switching ? 'Đang chuyển...' : 'Đăng xuất & sang đăng nhập quản trị'}
              </button>
            </div>
          }
        />
      </div>
    );
  }

  return <>{children}</>;
}

export function StudentGuestRoute({ children }: { children: ReactNode }) {
  const { user, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="auth-shell">
        <LoadingState label="Đang kiểm tra phiên làm việc..." />
      </div>
    );
  }

  if (user) {
    return <Navigate to={user.role === 'ADMIN' ? '/admin' : '/overview'} replace />;
  }

  return <>{children}</>;
}

export function AdminGuestRoute({ children }: { children: ReactNode }) {
  const { user, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="admin-auth-shell">
        <LoadingState label="Đang kiểm tra phiên quản trị..." />
      </div>
    );
  }

  if (user?.role === 'ADMIN') {
    return <Navigate to="/admin" replace />;
  }

  return <>{children}</>;
}
