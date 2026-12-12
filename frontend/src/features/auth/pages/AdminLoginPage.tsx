import { Eye, EyeOff, Lock, ShieldCheck } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { useAuth } from '../context/AuthContext';

interface AdminLoginLocationState {
  from?: string;
}

export function AdminLoginPage() {
  const { login, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const state = (location.state as AdminLoginLocationState | null) ?? null;

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);

    const localErrors: Record<string, string> = {};
    if (!email.trim()) {
      localErrors.email = 'Vui lòng nhập email quản trị.';
    }
    if (!password) {
      localErrors.password = 'Vui lòng nhập mật khẩu.';
    }
    if (Object.keys(localErrors).length > 0) {
      setFieldErrors(localErrors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      const profile = await login({ email: email.trim(), password });
      if (profile.role !== 'ADMIN') {
        await logout();
        setFormError(
          'Tài khoản này không có quyền quản trị viên (ADMIN). Vui lòng sử dụng trang đăng nhập dành cho người học.',
        );
        return;
      }

      const target =
        state?.from && state.from.startsWith('/admin') && state.from !== '/admin/login'
          ? state.from
          : '/admin';
      navigate(target, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setFieldErrors(err.fieldErrors);
        setFormError(err.message);
      } else {
        setFormError('Đăng nhập quản trị thất bại. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="admin-auth-shell">
      <div className="admin-auth-column">
        <div className="admin-auth-brand-wrap">
          <span className="admin-portal-pill">
            <Lock size={12} />
            <span>Cổng quản trị hệ thống · Admin Portal</span>
          </span>
          <div className="admin-auth-brand">
            <span className="admin-auth-brand-mark" aria-hidden="true">
              <ShieldCheck size={23} />
            </span>
            <span className="admin-auth-brand-title">Quản trị ôn thi</span>
          </div>
        </div>

        <main className="admin-auth-card">
          <div className="admin-auth-card-accent" aria-hidden="true" />

          <div className="admin-auth-card-body">
            <div className="auth-card-head">
              <h1 className="auth-card-title" style={{ fontSize: 26, lineHeight: '33px' }}>
                Đăng nhập quản trị
              </h1>
              <p className="auth-card-subtitle">
                Sử dụng tài khoản quản trị viên để theo dõi hệ thống, quản lý người dùng và xử lý
                báo lỗi câu hỏi.
              </p>
            </div>

            <div className="admin-security-note">
              <ShieldCheck size={16} color="#2563eb" style={{ flexShrink: 0 }} />
              <span>Khu vực nội bộ — chỉ tài khoản vai trò ADMIN mới được cấp phiên truy cập.</span>
            </div>

            <form className="form-stack" onSubmit={handleSubmit} noValidate>
              {formError ? <ErrorAlert message={formError} /> : null}

              <div className="form-field">
                <label className="form-label" htmlFor="admin-email">
                  Email quản trị
                </label>
                <input
                  id="admin-email"
                  type="email"
                  autoComplete="email"
                  className={`form-input${fieldErrors.email ? ' has-error' : ''}`}
                  placeholder="admin@cohortprep.local"
                  value={email}
                  onChange={(e) => {
                    setEmail(e.target.value);
                    if (fieldErrors.email) {
                      setFieldErrors((prev) => ({ ...prev, email: '' }));
                    }
                  }}
                  disabled={submitting}
                />
                {fieldErrors.email ? (
                  <span className="field-error">{fieldErrors.email}</span>
                ) : null}
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="admin-password">
                  Mật khẩu
                </label>
                <div className="input-wrap">
                  <input
                    id="admin-password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    className={`form-input with-right-icon${fieldErrors.password ? ' has-error' : ''}`}
                    placeholder="Nhập mật khẩu quản trị"
                    value={password}
                    onChange={(e) => {
                      setPassword(e.target.value);
                      if (fieldErrors.password) {
                        setFieldErrors((prev) => ({ ...prev, password: '' }));
                      }
                    }}
                    disabled={submitting}
                  />
                  <button
                    type="button"
                    className="input-eye-btn"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                    title={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                  >
                    {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                  </button>
                </div>
                {fieldErrors.password ? (
                  <span className="field-error">{fieldErrors.password}</span>
                ) : null}
              </div>

              <div style={{ paddingTop: 4 }}>
                <button
                  type="submit"
                  className="btn btn-admin-primary btn-full"
                  disabled={submitting}
                >
                  {submitting ? (
                    <>
                      <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                      <span>Đang xác thực quản trị...</span>
                    </>
                  ) : (
                    <span>Vào trang quản trị</span>
                  )}
                </button>
              </div>
            </form>

            <div className="auth-card-divider">
              <Link to="/login">← Quay lại đăng nhập người học</Link>
            </div>
          </div>
        </main>

        <div className="admin-auth-footnote">
          Trợ lý ôn thi · Phiên quản trị được bảo vệ bằng cookie HttpOnly &amp; CSRF
        </div>
      </div>
    </div>
  );
}
