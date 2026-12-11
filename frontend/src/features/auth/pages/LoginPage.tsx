import { LogIn } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, SuccessAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { useAuth } from '../context/AuthContext';

interface LoginLocationState {
  from?: string;
  registeredEmail?: string;
  notice?: string;
}

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const state = (location.state as LoginLocationState | null) ?? null;

  const [email, setEmail] = useState(state?.registeredEmail ?? '');
  const [password, setPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);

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
      const target =
        state?.from && state.from !== '/login' && state.from !== '/register'
          ? state.from
          : profile.role === 'ADMIN'
            ? '/admin'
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
      title="Đăng nhập"
      subtitle="Tiếp tục quản lý môn học, chương ôn tập và lộ trình thi của bạn."
      footer={
        <>
          Chưa có tài khoản sinh viên? <Link to="/register">Đăng ký ngay</Link>
        </>
      }
    >
      <form className="form-stack" onSubmit={handleSubmit} noValidate>
        {state?.notice ? <SuccessAlert message={state.notice} /> : null}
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
            placeholder="sv.nguyenvana@truong.edu.vn"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.email ? <span className="field-error">{fieldErrors.email}</span> : null}
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="login-password">
            Mật khẩu
          </label>
          <input
            id="login-password"
            type="password"
            autoComplete="current-password"
            className={`form-input${fieldErrors.password ? ' has-error' : ''}`}
            placeholder="Nhập mật khẩu của bạn"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.password ? (
            <span className="field-error">{fieldErrors.password}</span>
          ) : null}
        </div>

        <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
          {submitting ? (
            <>
              <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
              <span>Đang đăng nhập...</span>
            </>
          ) : (
            <>
              <LogIn size={16} />
              <span>Đăng nhập</span>
            </>
          )}
        </button>
      </form>
    </AuthLayout>
  );
}
