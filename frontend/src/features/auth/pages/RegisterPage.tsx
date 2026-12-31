import { Eye, EyeOff } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { POLICY_VERSION } from '../../account/LegalPage';
import { ApiError, apiRequest } from '../../../shared/api/httpClient';
import { ErrorAlert, InfoAlert, WarningAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { fetchOAuthProviders } from '../api/authApi';
import { AuthSubmitButton } from '../components/AuthSubmitButton';
import { GoogleAuthButton } from '../components/GoogleAuthButton';
import { PasswordStrengthMeter } from '../components/PasswordStrengthMeter';
import { useAuth } from '../context/AuthContext';
import { mapOAuthErrorCode, type OAuthBannerMessage } from '../utils/oauthErrors';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [googleConfigured, setGoogleConfigured] = useState(false);
  const [googleLoading, setGoogleLoading] = useState(false);
  const [oauthBanner, setOauthBanner] = useState<OAuthBannerMessage | null>(() =>
    mapOAuthErrorCode(new URLSearchParams(window.location.search).get('oauthError')));
  const [accepted, setAccepted] = useState(false);
  const [googleRegisteredWarning, setGoogleRegisteredWarning] = useState<string | null>(null);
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

  async function handleGoogleRegister() {
    if (!accepted) return;
    if (googleLoading || submitting) return;
    setFormError(null);
    setGoogleRegisteredWarning(null);
    if (!googleConfigured) {
      setOauthBanner(mapOAuthErrorCode('GOOGLE_NOT_CONFIGURED'));
      return;
    }
    setGoogleLoading(true);
    try {
      const { url } = await apiRequest<{ url: string }>('/api/v1/auth/oauth/google/register', {
        method: 'POST', body: { policyVersion: POLICY_VERSION },
      });
      window.location.assign(url);
    } catch (err) {
      setGoogleLoading(false);
      setFormError(err instanceof ApiError ? err.message : 'Không thể kết nối Google.');
    }
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (!accepted) return;
    if (submitting || googleLoading) return;
    setFormError(null);
    setOauthBanner(null);
    setGoogleRegisteredWarning(null);

    const localErrors: Record<string, string> = {};
    if (displayName.trim().length < 2) {
      localErrors.displayName = 'Họ tên phải có ít nhất 2 ký tự.';
    }
    if (!email.trim() || !email.includes('@')) {
      localErrors.email = 'Vui lòng nhập email hợp lệ.';
    }
    if (password.length < 8) {
      localErrors.password = 'Mật khẩu phải có ít nhất 8 ký tự.';
    }
    if (confirmPassword !== password) {
      localErrors.confirmPassword = 'Mật khẩu xác nhận chưa khớp. Vui lòng kiểm tra lại.';
    }

    if (Object.keys(localErrors).length > 0) {
      setFieldErrors(localErrors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      const created = await register({
        policyVersion: POLICY_VERSION,
        displayName: displayName.trim(),
        email: email.trim(),
        password,
      });

      if (!created.emailVerified) {
        navigate('/verify-email', {
          replace: true,
          state: {
            email: created.email,
            justRegistered: true,
          },
        });
        return;
      }

      navigate('/login', {
        replace: true,
        state: {
          registeredEmail: created.email,
          notice: 'Tạo tài khoản thành công. Hãy đăng nhập để bắt đầu quản lý môn học của bạn.',
        },
      });
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.code === 'EMAIL_REGISTERED_WITH_GOOGLE') {
          setGoogleRegisteredWarning(err.message);
        } else {
          setFieldErrors(err.fieldErrors);
          setFormError(err.message);
        }
      } else {
        setFormError('Không thể hoàn tất đăng ký. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Tạo tài khoản mới"
      subtitle="Đăng ký miễn phí để lưu bộ câu hỏi và theo dõi tiến độ ôn thi."
      variant="register"
      footer={
        <span>
          Đã có tài khoản? <Link to="/login">Đăng nhập</Link>
        </span>
      }
    >
      <form className="form-stack auth-split-form" onSubmit={handleSubmit} noValidate>
        <label className="policy-check">
          <input type="checkbox" required checked={accepted} disabled={submitting || googleLoading}
            onChange={event => setAccepted(event.target.checked)} />
          <span>Tôi đồng ý với <Link to="/privacy" target="_blank">Chính sách quyền riêng tư</Link> và <Link to="/terms" target="_blank">Điều khoản sử dụng</Link>.</span>
        </label>
        <GoogleAuthButton
          label="Đăng ký nhanh với Google"
          dividerLabel="hoặc đăng ký bằng email"
          onClick={handleGoogleRegister}
          disabled={submitting || !accepted}
          loading={googleLoading}
          configured={googleConfigured}
        />

        {oauthBanner?.kind === 'info' ? <InfoAlert message={oauthBanner.text} /> : null}
        {oauthBanner?.kind === 'error' ? <ErrorAlert message={oauthBanner.text} /> : null}
        {googleRegisteredWarning ? (
          <WarningAlert
            message={googleRegisteredWarning}
            action={
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={handleGoogleRegister}
              >
                Đăng nhập bằng Google
              </button>
            }
          />
        ) : null}
        {formError ? <ErrorAlert message={formError} /> : null}

        <div className="form-field">
          <label className="form-label" htmlFor="register-display-name">
            Họ tên
          </label>
          <input
            id="register-display-name"
            type="text"
            autoComplete="name"
            className={`form-input auth-input${fieldErrors.displayName ? ' has-error' : ''}`}
            placeholder="Nguyễn Minh Anh"
            value={displayName}
            onChange={(e) => {
              setDisplayName(e.target.value);
              if (fieldErrors.displayName) {
                setFieldErrors((prev) => ({ ...prev, displayName: '' }));
              }
            }}
            disabled={submitting || googleLoading}
          />
          {fieldErrors.displayName ? (
            <span className="field-error">{fieldErrors.displayName}</span>
          ) : null}
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="register-email">
            Email
          </label>
          <input
            id="register-email"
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
          <span className="field-hint">
            Hệ thống sẽ gửi mã OTP 6 chữ số tới email này để xác thực tài khoản.
          </span>
        </div>

        <div className="auth-password-row">
          <div className="form-field">
            <label className="form-label" htmlFor="register-password">
              Mật khẩu
            </label>
            <div className="input-wrap">
              <input
                id="register-password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="new-password"
                className={`form-input auth-input with-right-icon${fieldErrors.password ? ' has-error' : ''}`}
                placeholder="≥ 8 ký tự"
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
              >
                {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
              </button>
            </div>
            {fieldErrors.password ? (
              <span className="field-error">{fieldErrors.password}</span>
            ) : null}
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="register-confirm-password">
              Xác nhận mật khẩu
            </label>
            <div className="input-wrap">
              <input
                id="register-confirm-password"
                type={showConfirmPassword ? 'text' : 'password'}
                autoComplete="new-password"
                className={`form-input auth-input with-right-icon${fieldErrors.confirmPassword ? ' has-error' : ''}`}
                placeholder="Nhập lại"
                value={confirmPassword}
                onChange={(e) => {
                  setConfirmPassword(e.target.value);
                  if (fieldErrors.confirmPassword) {
                    setFieldErrors((prev) => ({ ...prev, confirmPassword: '' }));
                  }
                }}
                disabled={submitting || googleLoading}
              />
              <button
                type="button"
                className="input-eye-btn"
                onClick={() => setShowConfirmPassword((prev) => !prev)}
                aria-label={showConfirmPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
              >
                {showConfirmPassword ? <EyeOff size={17} /> : <Eye size={17} />}
              </button>
            </div>
            {fieldErrors.confirmPassword ? (
              <span className="field-error" role="alert">
                {fieldErrors.confirmPassword}
              </span>
            ) : null}
          </div>
        </div>

        <PasswordStrengthMeter password={password} />

        <AuthSubmitButton
          label="Tạo tài khoản"
          loadingLabel="Đang tạo tài khoản & gửi OTP..."
          loading={submitting}
          disabled={submitting || googleLoading || !accepted}
        />
      </form>
    </AuthLayout>
  );
}
