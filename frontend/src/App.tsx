import { Compass } from 'lucide-react';
import { BrowserRouter, Link, Navigate, Route, Routes } from 'react-router-dom';
import { AdminDashboardPage } from './features/admin/pages/AdminDashboardPage';
import { GuestOnlyRoute, ProtectedRoute } from './features/auth/components/RouteGuards';
import { AuthProvider, useAuth } from './features/auth/context/AuthContext';
import { LoginPage } from './features/auth/pages/LoginPage';
import { RegisterPage } from './features/auth/pages/RegisterPage';
import { CourseDetailPage } from './features/courses/pages/CourseDetailPage';
import { CoursesPage } from './features/courses/pages/CoursesPage';
import { AppLayout } from './shared/components/AppLayout';
import { EmptyState, LoadingState } from './shared/components/States';

function RootRedirect() {
  const { user, isLoading } = useAuth();
  if (isLoading) {
    return (
      <div className="auth-shell">
        <LoadingState label="Đang khởi tạo TroLyOnThi..." />
      </div>
    );
  }
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  return <Navigate to={user.role === 'ADMIN' ? '/admin' : '/courses'} replace />;
}

function NotFoundPage() {
  const { user } = useAuth();
  return (
    <div className="main-container">
      <EmptyState
        icon={<Compass size={24} />}
        title="Không tìm thấy trang yêu cầu"
        description="Đường dẫn bạn truy cập không tồn tại hoặc đã thay đổi."
        action={
          <Link to={user ? '/courses' : '/login'} className="btn btn-primary">
            {user ? 'Về danh sách môn học' : 'Đi tới đăng nhập'}
          </Link>
        }
      />
    </div>
  );
}

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<RootRedirect />} />
          <Route
            path="/login"
            element={
              <GuestOnlyRoute>
                <LoginPage />
              </GuestOnlyRoute>
            }
          />
          <Route
            path="/register"
            element={
              <GuestOnlyRoute>
                <RegisterPage />
              </GuestOnlyRoute>
            }
          />

          <Route
            element={
              <ProtectedRoute>
                <AppLayout />
              </ProtectedRoute>
            }
          >
            <Route path="/courses" element={<CoursesPage />} />
            <Route path="/courses/:courseId" element={<CourseDetailPage />} />
            <Route
              path="/admin"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminDashboardPage />
                </ProtectedRoute>
              }
            />
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
