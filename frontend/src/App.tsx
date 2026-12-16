import { Compass } from 'lucide-react';
import { BrowserRouter, Link, Navigate, Route, Routes } from 'react-router-dom';
import { AccountSecurityPage } from './features/account/pages/AccountSecurityPage';
import { AdminDashboardPage } from './features/admin/pages/AdminDashboardPage';
import { AdminUsersPage } from './features/admin/pages/AdminUsersPage';
import {
  AdminGuestRoute,
  AdminProtectedRoute,
  StudentGuestRoute,
  StudentProtectedRoute,
} from './features/auth/components/RouteGuards';
import { AuthProvider, useAuth } from './features/auth/context/AuthContext';
import { AccountLinkPage } from './features/auth/pages/AccountLinkPage';
import { AdminLoginPage } from './features/auth/pages/AdminLoginPage';
import { ForgotPasswordPage } from './features/auth/pages/ForgotPasswordPage';
import { LoginPage } from './features/auth/pages/LoginPage';
import { RegisterPage } from './features/auth/pages/RegisterPage';
import { VerifyEmailPage } from './features/auth/pages/VerifyEmailPage';
import { StudyTogetherPage } from './features/cohorts/pages/StudyTogetherPage';
import { CoursesPage } from './features/courses/pages/CoursesPage';
import { OverviewPage } from './features/overview/pages/OverviewPage';
import { AdminLayout } from './shared/components/AdminLayout';
import { ComingSoonPage } from './shared/components/ComingSoonPage';
import { EmptyState, LoadingState } from './shared/components/States';
import { StudentLayout } from './shared/components/StudentLayout';

function RootRedirect() {
  const { user, isLoading } = useAuth();
  if (isLoading) {
    return (
      <div className="auth-shell">
        <LoadingState label="Đang khởi tạo Trợ lý ôn thi..." />
      </div>
    );
  }
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  return <Navigate to={user.role === 'ADMIN' ? '/admin' : '/overview'} replace />;
}

function NotFoundPage() {
  const { user } = useAuth();
  const home = user?.role === 'ADMIN' ? '/admin' : user ? '/overview' : '/login';
  return (
    <div className="main-container">
      <EmptyState
        icon={<Compass size={24} />}
        title="Không tìm thấy trang yêu cầu"
        description="Đường dẫn bạn truy cập không tồn tại hoặc đã thay đổi."
        action={
          <Link to={home} className="btn btn-primary">
            {user ? 'Về trang chính' : 'Đi tới đăng nhập'}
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

          {/* Cổng người học */}
          <Route
            path="/login"
            element={
              <StudentGuestRoute>
                <LoginPage />
              </StudentGuestRoute>
            }
          />
          <Route
            path="/register"
            element={
              <StudentGuestRoute>
                <RegisterPage />
              </StudentGuestRoute>
            }
          />
          <Route
            path="/verify-email"
            element={
              <StudentGuestRoute>
                <VerifyEmailPage />
              </StudentGuestRoute>
            }
          />
          <Route
            path="/forgot-password"
            element={
              <StudentGuestRoute>
                <ForgotPasswordPage />
              </StudentGuestRoute>
            }
          />
          <Route
            path="/oauth/link"
            element={
              <StudentGuestRoute>
                <AccountLinkPage />
              </StudentGuestRoute>
            }
          />

          <Route
            element={
              <StudentProtectedRoute>
                <StudentLayout />
              </StudentProtectedRoute>
            }
          >
            <Route path="/overview" element={<OverviewPage />} />
            <Route path="/courses" element={<CoursesPage />} />
            <Route path="/courses/:courseId" element={<CoursesPage />} />
            <Route path="/study-together" element={<StudyTogetherPage />} />
            <Route path="/account" element={<AccountSecurityPage />} />
            <Route
              path="/question-bank"
              element={
                <ComingSoonPage
                  title="Kho đề"
                  subtitle="Khám phá bộ câu hỏi theo lớp học phần và chia sẻ đề ôn tập chung."
                  phaseNote="Phân hệ Kho đề và Lớp học phần sẽ cho phép bạn tìm, lọc và làm lại các bộ câu hỏi đã được duyệt theo từng môn và chương."
                  backTo="/courses"
                  backLabel="Quay về Môn học"
                />
              }
            />
            <Route
              path="/mistakes"
              element={
                <ComingSoonPage
                  title="Sổ câu sai"
                  subtitle="Tự động lưu những câu trả lời chưa đúng để ôn tập tập trung theo chủ đề."
                  phaseNote="Sau khi bạn làm bài trắc nghiệm trên hệ thống, mọi câu làm sai sẽ được gom tự động tại đây để ôn lại cho tới khi nắm vững."
                  backTo="/courses"
                  backLabel="Quay về Môn học"
                />
              }
            />
            <Route
              path="/progress"
              element={
                <ComingSoonPage
                  title="Tiến độ"
                  subtitle="Biểu đồ mức độ thành thạo theo từng môn học và chương học phần."
                  phaseNote="Màn Tiến độ sẽ trực quan hóa tỷ lệ đúng theo từng chương và gợi ý chương ưu tiên cần ôn trước kỳ thi."
                  backTo="/courses"
                  backLabel="Quay về Môn học"
                />
              }
            />
            <Route
              path="/history"
              element={
                <ComingSoonPage
                  title="Lịch sử"
                  subtitle="Xem lại toàn bộ các lượt làm bài, điểm số và lời giải chi tiết."
                  phaseNote="Mọi lượt làm đề trắc nghiệm và phiên ôn tập chung sẽ được lưu lại tại đây để bạn đối chiếu tiến bộ theo thời gian."
                  backTo="/courses"
                  backLabel="Quay về Môn học"
                />
              }
            />
          </Route>

          {/* Cổng quản trị riêng biệt (/admin -> /admin/login khi chưa đăng nhập) */}
          <Route
            path="/admin/login"
            element={
              <AdminGuestRoute>
                <AdminLoginPage />
              </AdminGuestRoute>
            }
          />

          <Route
            path="/admin"
            element={
              <AdminProtectedRoute>
                <AdminLayout />
              </AdminProtectedRoute>
            }
          >
            <Route index element={<AdminDashboardPage />} />
            <Route path="users" element={<AdminUsersPage />} />
            <Route
              path="review"
              element={
                <ComingSoonPage
                  title="Duyệt câu hỏi"
                  subtitle="Đối chiếu câu hỏi do người học đóng góp trước khi công bố vào kho đề theo lớp."
                  phaseNote="Phân hệ Duyệt câu hỏi sẽ được kích hoạt ngay sau khi hoàn tất phân hệ lớp học phần và kho câu hỏi."
                  backTo="/admin"
                  backLabel="Quay về Tổng quan quản trị"
                />
              }
            />
            <Route
              path="reports"
              element={
                <ComingSoonPage
                  title="Câu hỏi & Báo lỗi"
                  subtitle="Tiếp nhận và xử lý phản hồi sai đáp án, thiếu lời giải từ sinh viên."
                  phaseNote="Trang xử lý báo lỗi câu hỏi sẽ được kết nối dữ liệu thực cùng với phân hệ kho câu hỏi và lượt làm bài."
                  backTo="/admin"
                  backLabel="Quay về Tổng quan quản trị"
                />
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
