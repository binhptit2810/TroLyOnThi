import { useToast } from '../../../shared/components/ToastProvider';
import { MailCheck, RefreshCw } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, InfoAlert, SuccessAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { resendVerificationOtp } from '../api/authApi';
import { OtpCodeInput } from '../components/OtpCodeInput';
import { useAuth } from '../context/AuthContext';

interface VerifyLocationState {
  email?: string;
  justRegistered?: boolean;
  fromUnverifiedLogin?: boolean;
}

export function VerifyEmailPage() {
  const notify = useToast();
  const { verifyEmail } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const state = (location.state as VerifyLocationState | null) ?? null;

  const initialEmail = state?.email ?? searchParams.get('email') ?? '';

  const [email, setEmail] = useState(initialEmail);
  const [editingEmail, setEditingEmail] = useState(!initialEmail);
  const [otp, setOtp] = useState('');
  const [cooldown, setCooldown] = useState(state?.justRegistered ? 60 : 0);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(
    state?.justRegistered
      ? 'Mã OTP 6 chữ số đã được gửi tới email của bạn. Nhập mã OTP bên dưới để hoàn tất tạo tài khoản.'
      : null,
  );
  const [submitting, setSubmitting] = useState(false);
  const [resending, setResending] = useState(false);

  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = window.setInterval(() => {
      setCooldown((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [cooldown]);

  async function handleVerify(event: FormEvent) {
    event.preventDefault();
    setFormError(null);

    const trimmedEmail = email.trim();
    const localErrors: Record<string, string> = {};
    if (!trimmedEmail || !trimmedEmail.includes('@')) {
      localErrors.email = 'Vui lòng nhập email hợp lệ.';
    }
    if (!/^\d{6}$/.test(otp)) {
      localErrors.otp = 'Vui lòng nhập đủ 6 chữ số của mã OTP.';
    }
    if (Object.keys(localErrors).length > 0) {
      setFieldErrors(localErrors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      await verifyEmail({ email: trimmedEmail, otp });
      notify('Đã xác thực email thành công.');
      navigate('/overview', { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setFieldErrors(err.fieldErrors);
        setFormError(err.message);
      } else {
        setFormError('Không thể xác thực mã OTP lúc này. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  async function handleResend() {
    setFormError(null);
    setStatusMessage(null);
    const trimmedEmail = email.trim();
    if (!trimmedEmail || !trimmedEmail.includes('@')) {
      setFieldErrors({ email: 'Vui lòng nhập email hợp lệ trước khi gửi lại mã.' });
      setEditingEmail(true);
      return;
    }

    setResending(true);
    try {
      const res = await resendVerificationOtp({ email: trimmedEmail });
      setStatusMessage(res.message);
      setCooldown(res.cooldownSeconds || 60);
      setOtp('');
    } catch (err) {
      if (err instanceof ApiError) {
        setFormError(err.message);
      } else {
        setFormError('Không thể gửi lại mã OTP. Vui lòng thử lại sau.');
      }
    } finally {
      setResending(false);
    }
  }

  return (
    <AuthLayout
      title="Xác thực email"
      subtitle="Nhập mã OTP 6 chữ số đã được gửi tới hộp thư của bạn để kích hoạt tài khoản."
      footer={
        <span>
          Đã xác thực rồi? <Link to="/login">Quay lại đăng nhập</Link>
        </span>
      }
    >
      <form className="form-stack" onSubmit={handleVerify} noValidate>
        <div className="verify-mail-banner">
          <span className="verify-mail-icon" aria-hidden="true">
            <MailCheck size={20} />
          </span>
          <div className="verify-mail-copy">
            <div className="verify-mail-label">Mã OTP được gửi tới:</div>
            {editingEmail ? (
              <input
                id="verify-email-input"
                type="email"
                autoComplete="email"
                className={`form-input form-input-sm${fieldErrors.email ? ' has-error' : ''}`}
                placeholder="name@example.com"
                value={email}
                onChange={(e) => {
                  setEmail(e.target.value);
                  if (fieldErrors.email) {
                    setFieldErrors((prev) => ({ ...prev, email: '' }));
                  }
                }}
                disabled={submitting || resending}
              />
            ) : (
              <div className="verify-mail-row">
                <strong className="verify-mail-address">{email}</strong>
                <button
                  type="button"
                  className="form-aux-link"
                  onClick={() => setEditingEmail(true)}
                >
                  Đổi email
                </button>
              </div>
            )}
            {fieldErrors.email ? <span className="field-error">{fieldErrors.email}</span> : null}
          </div>
        </div>

        {statusMessage ? <SuccessAlert message={statusMessage} /> : null}
        {state?.fromUnverifiedLogin && !statusMessage ? (
          <InfoAlert message="Tài khoản của bạn chưa kích hoạt. Nhập mã OTP đã nhận hoặc bấm Gửi lại mã OTP bên dưới." />
        ) : null}
        {formError ? <ErrorAlert message={formError} /> : null}

        <div className="form-field">
          <label className="form-label" htmlFor="verify-otp-0">
            Mã xác thực (6 chữ số)
          </label>
          <OtpCodeInput
            idPrefix="verify-otp"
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
          <span className="field-hint">
            Mã có hiệu lực trong 10 phút. Kiểm tra thêm mục Spam / Quảng cáo nếu chưa thấy email.
          </span>
        </div>

        <button
          type="submit"
          className="btn btn-primary btn-full"
          disabled={submitting || otp.length < 6}
        >
          {submitting ? (
            <>
              <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
              <span>Đang xác thực...</span>
            </>
          ) : (
            <span>Xác thực &amp; Kích hoạt tài khoản</span>
          )}
        </button>

        <div className="otp-meta-row">
          <span className="field-hint">Chưa nhận được mã?</span>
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
    </AuthLayout>
  );
}
