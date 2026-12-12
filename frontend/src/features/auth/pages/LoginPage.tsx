import { Eye, EyeOff } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, InfoAlert, SuccessAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { useAuth } from '../context/AuthContext';

interface LoginLocationState {
  from?: string;
  registeredEmail?: string;
  notice?: string;
}

export function LoginPage() {
  const { login, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const state = (location.state as LoginLocationState | null) ?? null;

  const [email, setEmail] = useState(state?.registeredEmail ?? '');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [forgotNotice, setForgotNotice] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    setForgotNotice(false);

    const localErrors: Record<string, string> = {};
    if (!email.trim()) {
      localErrors.email = 'Vui lòng nhập email.';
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
      if (profile.role === 'ADMIN') {
        await logout();
        setFormError(
          'Tài khoản này thuộc quản trị viên. Vui lòng truy cập trực tiếp đường dẫn /admin để đăng nhập quản trị.',
        );
        return;
      }

      const target =
        state?.from &&
        state.from !== '/login' &&
        state.from !== '/register' &&
        !state.from.startsWith('/admin')
          ? state.from
          : '/courses';
      navigate(target, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setFieldErrors(err.fieldErrors);
        setFormError(err.message);
      } else {
        setFormError('Đăng nhập thất bại. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Đăng nhập người học"
      subtitle="Tiếp tục ôn tập các môn học và bộ câu hỏi của bạn."
      footer={
        <span>
          Chưa có tài khoản? <Link to="/register">Đăng ký ngay</Link>
        </span>
      }
    >
      <form className="form-stack" onSubmit={handleSubmit} noValidate>
        {state?.notice ? <SuccessAlert message={state.notice} /> : null}
        {forgotNotice ? (
          <InfoAlert message="Tính năng khôi phục mật khẩu đang được phát triển và sẽ sớm ra mắt." />
        ) : null}
        {formError ? <ErrorAlert message={formError} /> : null}

        <div className="form-field">
          <label className="form-label" htmlFor="login-email">
            Email
          </label>
          <input
            id="login-email"
            type="email"
            autoComplete="email"
            className={`form-input${fieldErrors.email ? ' has-error' : ''}`}
            placeholder="minhanh.sv@uit.edu.vn"
            value={email}
            onChange={(e) => {
              setEmail(e.target.value);
              if (fieldErrors.email) {
                setFieldErrors((prev) => ({ ...prev, email: '' }));
              }
            }}
            disabled={submitting}
          />
          {fieldErrors.email ? <span className="field-error">{fieldErrors.email}</span> : null}
        </div>

        <div className="form-field">
          <div className="form-label-row">
            <label className="form-label" htmlFor="login-password">
              Mật khẩu
            </label>
            <button
              type="button"
              className="form-aux-link"
              onClick={() => setForgotNotice(true)}
            >
              Quên mật khẩu?
            </button>
          </div>
          <div className="input-wrap">
            <input
              id="login-password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="current-password"
              className={`form-input with-right-icon${fieldErrors.password ? ' has-error' : ''}`}
              placeholder="Nhập mật khẩu"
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
          <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
            {submitting ? (
              <>
                <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                <span>Đang đăng nhập...</span>
              </>
            ) : (
              <span>Đăng nhập</span>
            )}
          </button>
        </div>
      </form>
    </AuthLayout>
  );
}
