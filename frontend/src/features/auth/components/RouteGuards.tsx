import { ShieldAlert } from 'lucide-react';
import type { ReactNode } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { EmptyState, LoadingState } from '../../../shared/components/States';
import { useAuth } from '../context/AuthContext';
import type { UserRole } from '../types';

interface ProtectedRouteProps {
  children: ReactNode;
  requiredRole?: UserRole;
}

export function ProtectedRoute({ children, requiredRole }: ProtectedRouteProps) {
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

  if (requiredRole && user.role !== requiredRole) {
    return (
      <EmptyState
        icon={<ShieldAlert size={24} />}
        title="Không có quyền truy cập khu vực quản trị"
        description="Trang này chỉ dành cho tài khoản quản trị viên (ADMIN). Bạn có thể quay về danh sách môn học của mình."
        action={
          <Link to="/courses" className="btn btn-primary">
            Quay về môn học của tôi
          </Link>
        }
      />
    );
  }

  return <>{children}</>;
}

export function GuestOnlyRoute({ children }: { children: ReactNode }) {
  const { user, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="auth-shell">
        <LoadingState label="Đang kiểm tra phiên làm việc..." />
      </div>
    );
  }

  if (user) {
    return <Navigate to={user.role === 'ADMIN' ? '/admin' : '/courses'} replace />;
  }

  return <>{children}</>;
}
