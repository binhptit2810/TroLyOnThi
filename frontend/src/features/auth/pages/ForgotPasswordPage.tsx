import { ArrowLeft, Eye, EyeOff, KeyRound, RefreshCw } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, InfoAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { requestPasswordReset, resetPasswordWithOtp } from '../api/authApi';
import { OtpCodeInput } from '../components/OtpCodeInput';
import { PasswordStrengthMeter } from '../components/PasswordStrengthMeter';

interface ForgotLocationState {
  email?: string;
}

export function ForgotPasswordPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const state = (location.state as ForgotLocationState | null) ?? null;

  const [step, setStep] = useState<'request' | 'reset'>('request');
  const [email, setEmail] = useState(state?.email ?? '');
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [cooldown, setCooldown] = useState(0);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [infoMessage, setInfoMessage] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [resending, setResending] = useState(false);

  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = window.setInterval(() => {
      setCooldown((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [cooldown]);

  async function handleRequestOtp(event: FormEvent) {
    event.preventDefault();
    setFormError(null);
    setInfoMessage(null);

    const trimmedEmail = email.trim();
    if (!trimmedEmail || !trimmedEmail.includes('@')) {
      setFieldErrors({ email: 'Vui lòng nhập email hợp lệ.' });
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      const res = await requestPasswordReset({ email: trimmedEmail });
      setInfoMessage(res.message);
      setCooldown(res.cooldownSeconds || 60);
      setStep('reset');
    } catch (err) {
      if (err instanceof ApiError) {
        setFieldErrors(err.fieldErrors);
        setFormError(err.message);
      } else {
        setFormError('Không thể gửi yêu cầu đặt lại mật khẩu. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  async function handleResend() {
    setFormError(null);
    setResending(true);
    try {
      const res = await requestPasswordReset({ email: email.trim() });
      setInfoMessage(res.message);
      setCooldown(res.cooldownSeconds || 60);
      setOtp('');
    } catch (err) {
      if (err instanceof ApiError) {
        setFormError(err.message);
      } else {
        setFormError('Không thể gửi lại mã OTP lúc này.');
      }
    } finally {
      setResending(false);
    }
  }

  async function handleResetPassword(event: FormEvent) {
    event.preventDefault();
    setFormError(null);

    const localErrors: Record<string, string> = {};
    if (!/^\d{6}$/.test(otp)) {
      localErrors.otp = 'Vui lòng nhập đủ 6 chữ số của mã OTP.';
    }
    if (newPassword.length < 8) {
      localErrors.newPassword = 'Mật khẩu mới phải có ít nhất 8 ký tự.';
    }
    if (confirmPassword !== newPassword) {
      localErrors.confirmPassword = 'Mật khẩu xác nhận chưa khớp.';
    }
    if (Object.keys(localErrors).length > 0) {
      setFieldErrors(localErrors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      const res = await resetPasswordWithOtp({
        email: email.trim(),
        otp,
        newPassword,
      });
      navigate('/login', {
        replace: true,
        state: {
          registeredEmail: email.trim(),
          notice: res.message,
        },
      });
    } catch (err) {
      if (err instanceof ApiError) {
        setFieldErrors(err.fieldErrors);
        setFormError(err.message);
      } else {
        setFormError('Không thể đặt lại mật khẩu. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title={step === 'request' ? 'Quên mật khẩu' : 'Đặt lại mật khẩu mới'}
      subtitle={
        step === 'request'
          ? 'Nhập email tài khoản của bạn. Chúng tôi sẽ gửi mã OTP 6 chữ số qua Brevo để xác nhận.'
          : 'Nhập mã OTP vừa nhận trong hộp thư và tạo mật khẩu mới cho tài khoản.'
      }
      footer={
        <span>
          Nhớ mật khẩu rồi? <Link to="/login">Quay lại đăng nhập</Link>
        </span>
      }
    >
      {step === 'request' ? (
        <form className="form-stack" onSubmit={handleRequestOtp} noValidate>
          {formError ? <ErrorAlert message={formError} /> : null}

          <div className="form-field">
            <label className="form-label" htmlFor="forgot-email">
              Email tài khoản
            </label>
            <input
              id="forgot-email"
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

          <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
            {submitting ? (
              <>
                <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                <span>Đang gửi mã OTP...</span>
              </>
            ) : (
              <>
                <KeyRound size={16} />
                <span>Gửi mã OTP đặt lại mật khẩu</span>
              </>
            )}
          </button>
        </form>
      ) : (
        <form className="form-stack" onSubmit={handleResetPassword} noValidate>
          <div className="verify-mail-banner">
            <span className="verify-mail-icon" aria-hidden="true">
              <KeyRound size={19} />
            </span>
            <div className="verify-mail-copy">
              <div className="verify-mail-label">Đang khôi phục cho tài khoản:</div>
              <div className="verify-mail-row">
                <strong className="verify-mail-address">{email.trim()}</strong>
                <button
                  type="button"
                  className="form-aux-link"
                  onClick={() => {
                    setStep('request');
                    setOtp('');
                    setFormError(null);
                  }}
                >
                  <ArrowLeft size={12} style={{ verticalAlign: '-2px', marginRight: 2 }} />
                  Đổi email
                </button>
              </div>
            </div>
          </div>

          {infoMessage ? <InfoAlert message={infoMessage} /> : null}
          {formError ? <ErrorAlert message={formError} /> : null}

          <div className="form-field">
            <label className="form-label" htmlFor="reset-otp-0">
              Mã xác thực OTP (6 chữ số)
            </label>
            <OtpCodeInput
              idPrefix="reset-otp"
              value={otp}
              onChange={(next) => {
                setOtp(next);
                if (fieldErrors.otp) {
                  setFieldErrors((prev) => ({ ...prev, otp: '' }));
                }
              }}
              disabled={submitting}
              hasError={Boolean(fieldErrors.otp)}
            />
            {fieldErrors.otp ? <span className="field-error">{fieldErrors.otp}</span> : null}
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="reset-new-password">
              Mật khẩu mới
            </label>
            <div className="input-wrap">
              <input
                id="reset-new-password"
                type={showNewPassword ? 'text' : 'password'}
                autoComplete="new-password"
                className={`form-input with-right-icon${fieldErrors.newPassword ? ' has-error' : ''}`}
                placeholder="Tối thiểu 8 ký tự"
                value={newPassword}
                onChange={(e) => {
                  setNewPassword(e.target.value);
                  if (fieldErrors.newPassword) {
                    setFieldErrors((prev) => ({ ...prev, newPassword: '' }));
                  }
                }}
                disabled={submitting}
              />
              <button
                type="button"
                className="input-eye-btn"
                onClick={() => setShowNewPassword((prev) => !prev)}
                aria-label={showNewPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
              >
                {showNewPassword ? <EyeOff size={18} /> : <Eye size={18} />}
              </button>
            </div>
            {fieldErrors.newPassword ? (
              <span className="field-error">{fieldErrors.newPassword}</span>
            ) : null}
            <PasswordStrengthMeter password={newPassword} />
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="reset-confirm-password">
              Xác nhận mật khẩu mới
            </label>
            <div className="input-wrap">
              <input
                id="reset-confirm-password"
                type={showConfirmPassword ? 'text' : 'password'}
                autoComplete="new-password"
                className={`form-input with-right-icon${fieldErrors.confirmPassword ? ' has-error' : ''}`}
                placeholder="Nhập lại mật khẩu mới"
                value={confirmPassword}
                onChange={(e) => {
                  setConfirmPassword(e.target.value);
                  if (fieldErrors.confirmPassword) {
                    setFieldErrors((prev) => ({ ...prev, confirmPassword: '' }));
                  }
                }}
                disabled={submitting}
              />
              <button
                type="button"
                className="input-eye-btn"
                onClick={() => setShowConfirmPassword((prev) => !prev)}
                aria-label={showConfirmPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
              >
                {showConfirmPassword ? <EyeOff size={18} /> : <Eye size={18} />}
              </button>
            </div>
            {fieldErrors.confirmPassword ? (
              <span className="field-error">{fieldErrors.confirmPassword}</span>
            ) : null}
          </div>

          <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
            {submitting ? (
              <>
                <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                <span>Đang cập nhật mật khẩu...</span>
              </>
            ) : (
              <span>Đặt lại mật khẩu</span>
            )}
          </button>

          <div className="otp-meta-row">
            <span className="field-hint">Chưa nhận được mã OTP?</span>
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={() => void handleResend()}
              disabled={resending || cooldown > 0}
            >
              <RefreshCw size={14} />
              <span>
                {resending
                  ? 'Đang gửi...'
                  : cooldown > 0
                    ? `Gửi lại sau ${cooldown}s`
                    : 'Gửi lại mã OTP'}
              </span>
            </button>
          </div>
        </form>
      )}
    </AuthLayout>
  );
}
