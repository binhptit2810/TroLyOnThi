import { Eye, EyeOff, MailCheck } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, InfoAlert, SuccessAlert, WarningAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { fetchOAuthProviders } from '../api/authApi';
import { GoogleAuthButton } from '../components/GoogleAuthButton';
import { useAuth } from '../context/AuthContext';
import { mapOAuthErrorCode, type OAuthBannerMessage } from '../utils/oauthErrors';

interface LoginLocationState {
  from?: string;
  registeredEmail?: string;
  notice?: string;
}

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams, setSearchParams] = useSearchParams();
  const state = (location.state as LoginLocationState | null) ?? null;

  const [email, setEmail] = useState(state?.registeredEmail ?? '');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [googleConfigured, setGoogleConfigured] = useState(false);
  const [googleLoading, setGoogleLoading] = useState(false);
  const [oauthBanner, setOauthBanner] = useState<OAuthBannerMessage | null>(null);
  const [unverifiedEmail, setUnverifiedEmail] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    fetchOAuthProviders(controller.signal)
      .then((cfg) => setGoogleConfigured(cfg.googleEnabled))
      .catch(() => setGoogleConfigured(false));
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const errCode = searchParams.get('oauthError');
    if (errCode) {
      setOauthBanner(mapOAuthErrorCode(errCode));
      setSearchParams({}, { replace: true });
    }
  }, [searchParams, setSearchParams]);

  function handleGoogleLogin() {
    if (googleLoading || submitting) return;
    setFormError(null);
    setUnverifiedEmail(null);

    if (!googleConfigured) {
      setOauthBanner(mapOAuthErrorCode('GOOGLE_NOT_CONFIGURED'));
      return;
    }

    setGoogleLoading(true);
    const redirectTarget =
      state?.from &&
      state.from.startsWith('/') &&
      !state.from.startsWith('/admin') &&
      state.from !== '/login' &&
      state.from !== '/register'
        ? state.from
        : '/overview';
    window.location.assign(
      `/api/v1/auth/oauth/google/authorize?mode=login&redirect=${encodeURIComponent(redirectTarget)}`,
    );
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (submitting || googleLoading) return;
    setFormError(null);
    setUnverifiedEmail(null);
    setOauthBanner(null);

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
        state.from !== '/oauth/link' &&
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
          onClick={handleGoogleLogin}
          disabled={submitting}
          loading={googleLoading}
          configured={googleConfigured}
        />

        {oauthBanner?.kind === 'info' ? <InfoAlert message={oauthBanner.text} /> : null}
        {oauthBanner?.kind === 'error' ? <ErrorAlert message={oauthBanner.text} /> : null}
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
            disabled={submitting || googleLoading}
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
              disabled={submitting || googleLoading}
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
            disabled={submitting || googleLoading}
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
