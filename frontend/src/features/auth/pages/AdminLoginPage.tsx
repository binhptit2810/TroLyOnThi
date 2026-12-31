import { supportsPasskeys, requestPhoneKey } from '../passkeys';
import { AdminEnrollment } from '../components/AdminEnrollment';
import { beginAdminLogin } from '../api/authApi';
import type { AdminChallenge } from '../types';
import { useToast } from '../../../shared/components/ToastProvider';
import { Eye, EyeOff, Lock, ShieldCheck } from 'lucide-react';
import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { useAuth } from '../context/AuthContext';

interface AdminLoginLocationState {
  from?: string;
}

export function AdminLoginPage() {
  const notify = useToast();
  const { adminLogin } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const state = (location.state as AdminLoginLocationState | null) ?? null;

  const [challenge, setChallenge] = useState<AdminChallenge>();
  const [code, setCode] = useState('');
  const [kept, setKept] = useState(false);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [retryKey, setRetryKey] = useState(false);

  async function login(withPasskey = false) {
    if (submitting) return;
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
      if (!challenge) {
        setRetryKey(false);
        setChallenge(await beginAdminLogin({ email: email.trim(), password }));
        setShowPassword(false);
        return;
      }
      if (withPasskey) {
        const options = retryKey ? (await beginAdminLogin({ email: email.trim(), password })).passkeyOptions
          : challenge.passkeyOptions;
        setRetryKey(true);
        if (!options) throw new Error();
        const passkey = await requestPhoneKey(options);
        await adminLogin({ email: email.trim(), password, passkey });
      } else {
        if (!code.trim() || (challenge.setupKey && !kept)) return;
        await adminLogin({ email: email.trim(), password, code: code.trim() });
      }

      const target =
        state?.from && state.from.startsWith('/admin') && state.from !== '/admin/login'
          ? state.from
          : '/admin';
      notify('Đăng nhập thành công.');
      navigate(target, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setFieldErrors(err.fieldErrors);
        setFormError(err.message);
      } else {
        setFormError(withPasskey ? 'Chưa xác nhận được Passkey. Thử lại hoặc nhập mã bên dưới.'
          : 'Đăng nhập quản trị thất bại. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="admin-auth-shell">
      <div className={challenge?.setupKey ? 'admin-auth-column is-enrolling' : 'admin-auth-column'}>
        <div className="admin-auth-brand-wrap">
          <span className="admin-portal-pill">
            <Lock size={12} />
            <span>Cổng quản trị hệ thống</span>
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
              <span>Chỉ tài khoản quản trị viên mới có thể đăng nhập tại đây.</span>
            </div>

            <form className="form-stack" onSubmit={event => { event.preventDefault(); void login(); }} noValidate>
              {formError ? <ErrorAlert message={formError} /> : null}

              {challenge ? <>
                {!challenge.setupKey && challenge.passkeyOptions && <div className="passkey-choice">
                  {supportsPasskeys() ? <>
                    <button type="button" className="btn btn-primary btn-full" disabled={submitting}
                      onClick={() => void login(true)}>Đăng nhập bằng Passkey</button>
                    <p>Để quét QR, chọn điện thoại hoặc máy tính bảng trong cửa sổ trình duyệt. Bật Bluetooth và dùng camera điện thoại, sau đó xác nhận mở khóa.</p>
                  </> : <p>Trình duyệt này chưa hỗ trợ Passkey. Hãy nhập mã bên dưới.</p>}
                </div>}
                {!challenge.setupKey && !challenge.passkeyOptions &&
                  <p className="page-subtitle">Muốn đăng nhập bằng QR? Sau khi nhập mã, hãy thêm Passkey ở Tổng quan quản trị.</p>}
                {challenge.setupKey && <AdminEnrollment email={email} setupKey={challenge.setupKey}
                  backupCodes={challenge.backupCodes} kept={kept} onKeptChange={setKept} />}
                <label className="form-field">
                  <span className="form-label">{challenge.setupKey ? '3. Nhập mã 6 số từ ứng dụng' : 'Mã xác thực hoặc mã dự phòng'}</span>
                  <input className="form-input" autoComplete="one-time-code" autoCapitalize="none"
                    spellCheck={false} maxLength={32} value={code} autoFocus={!challenge.setupKey}
                    onChange={e => setCode(e.target.value)} disabled={submitting} />
                </label>
                <button type="button" className="btn btn-secondary" disabled={submitting}
                  onClick={() => { setCode(''); setKept(false); setFormError(null); setPassword(''); setChallenge(undefined); }}>
                  Bắt đầu lại
                </button>
              </> : <>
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

              </>}
              <div style={{ paddingTop: 4 }}>
                <button
                  type="submit"
                  className="btn btn-admin-primary btn-full"
                  disabled={submitting || !!challenge && (!code.trim() || !!challenge.setupKey && !kept)}
                >
                  {submitting ? (
                    <>
                      <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                      <span>Đang xác thực quản trị...</span>
                    </>
                  ) : (
                    <span>{challenge ? 'Vào trang quản trị' : 'Tiếp tục xác thực'}</span>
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
