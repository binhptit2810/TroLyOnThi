import { Eye, EyeOff, MailCheck } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, InfoAlert, SuccessAlert, WarningAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { GoogleAuthButton } from '../components/GoogleAuthButton';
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
  const [showPassword, setShowPassword] = useState(false);
  const [googleNotice, setGoogleNotice] = useState(false);
  const [unverifiedEmail, setUnverifiedEmail] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    setUnverifiedEmail(null);
    setGoogleNotice(false);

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
      await login({ email: email.trim(), password });

      const target =
        state?.from &&
        state.from !== '/login' &&
        state.from !== '/register' &&
        state.from !== '/verify-email' &&
        state.from !== '/forgot-password' &&
        !state.from.startsWith('/admin')
          ? state.from
          : '/overview';
      navigate(target, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.code === 'EMAIL_NOT_VERIFIED') {
          setUnverifiedEmail(email.trim());
        } else {
          setFieldErrors(err.fieldErrors);
          setFormError(err.message);
        }
      } else {
        setFormError('Đăng nhập thất bại. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Chào mừng trở lại!"
      subtitle="Tiếp tục với Google hoặc nhập thông tin tài khoản của bạn."
      footer={
        <span>
          Chưa có tài khoản? <Link to="/register">Đăng ký miễn phí</Link>
        </span>
      }
    >
      <form className="form-stack auth-split-form" onSubmit={handleSubmit} noValidate>
        <GoogleAuthButton
          label="Đăng nhập với Google"
          dividerLabel="hoặc dùng email của bạn"
          onClick={() => setGoogleNotice(true)}
          disabled={submitting}
        />

        {googleNotice ? (
          <InfoAlert message="Đăng nhập bằng tài khoản Google đang được hoàn thiện và sẽ sớm ra mắt. Hiện tại bạn có thể đăng nhập bằng email đã xác thực." />
        ) : null}
        {state?.notice ? <SuccessAlert message={state.notice} /> : null}
        {unverifiedEmail ? (
          <WarningAlert
            message="Email này chưa được xác thực bằng mã OTP. Hãy xác thực ngay để kích hoạt tài khoản."
            action={
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() =>
                  navigate('/verify-email', {
                    state: { email: unverifiedEmail, fromUnverifiedLogin: true },
                  })
                }
              >
                <MailCheck size={14} />
                <span>Xác thực email ngay</span>
              </button>
            }
          />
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
            className={`form-input auth-input${fieldErrors.email ? ' has-error' : ''}`}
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
          <label className="form-label" htmlFor="login-password">
            Mật khẩu
          </label>
          <div className="input-wrap">
            <input
              id="login-password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="current-password"
              className={`form-input auth-input with-right-icon${fieldErrors.password ? ' has-error' : ''}`}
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
          <div className="auth-forgot-row">
            <Link
              to="/forgot-password"
              state={email.trim() ? { email: email.trim() } : undefined}
              className="form-aux-link"
            >
              Quên mật khẩu?
            </Link>
          </div>
        </div>

        <div className="auth-submit-wrap">
          <button
            type="submit"
            className="btn btn-primary btn-full auth-submit-btn"
            disabled={submitting}
          >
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
