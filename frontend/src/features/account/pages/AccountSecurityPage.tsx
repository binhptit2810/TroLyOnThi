import {
  CheckCircle2,
  Eye,
  EyeOff,
  KeyRound,
  Link2,
  Mail,
  RefreshCw,
  ShieldCheck,
  Unlink,
} from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, InfoAlert, SuccessAlert, WarningAlert } from '../../../shared/components/Alerts';
import { LoadingState } from '../../../shared/components/States';
import { OtpCodeInput } from '../../auth/components/OtpCodeInput';
import { PasswordStrengthMeter } from '../../auth/components/PasswordStrengthMeter';
import { useAuth } from '../../auth/context/AuthContext';
import type { AccountAuthMethods } from '../../auth/types';
import { mapOAuthErrorCode } from '../../auth/utils/oauthErrors';
import {
  fetchAccountAuthMethods,
  sendSetPasswordOtp,
  setOrChangeAccountPassword,
  unlinkGoogleAccount,
} from '../api/accountApi';

export function AccountSecurityPage() {
  const { refreshUser } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();

  const [methods, setMethods] = useState<AccountAuthMethods | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [bannerSuccess, setBannerSuccess] = useState<string | null>(null);
  const [bannerError, setBannerError] = useState<string | null>(null);
  const [bannerInfo, setBannerInfo] = useState<string | null>(null);

  // Liên kết / Hủy liên kết Google
  const [linkingGoogle, setLinkingGoogle] = useState(false);
  const [showUnlinkBox, setShowUnlinkBox] = useState(false);
  const [unlinkPassword, setUnlinkPassword] = useState('');
  const [unlinking, setUnlinking] = useState(false);

  // Thiết lập / Đổi mật khẩu
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmNewPassword, setConfirmNewPassword] = useState('');
  const [showCurrentPassword, setShowCurrentPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [otpSent, setOtpSent] = useState(false);
  const [otpCode, setOtpCode] = useState('');
  const [otpCooldown, setOtpCooldown] = useState(0);
  const [sendingOtp, setSendingOtp] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [passwordSuccess, setPasswordSuccess] = useState<string | null>(null);

  const loadAuthMethods = useCallback(async (signal?: AbortSignal) => {
    setLoading(true);
    setLoadError(null);
    try {
      const data = await fetchAccountAuthMethods(signal);
      setMethods(data);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setLoadError(
        err instanceof ApiError
          ? err.message
          : 'Không thể tải thông tin bảo mật tài khoản. Vui lòng thử lại.',
      );
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadAuthMethods(controller.signal);
    return () => controller.abort();
  }, [loadAuthMethods]);

  useEffect(() => {
    const linked = searchParams.get('oauthLinked');
    const oauthErr = searchParams.get('oauthError');
    if (linked === '1') {
      setBannerSuccess('Đã liên kết tài khoản Google thành công! Bạn có thể đăng nhập bằng Google từ bây giờ.');
      void refreshUser();
      setSearchParams({}, { replace: true });
    } else if (oauthErr) {
      const mapped = mapOAuthErrorCode(oauthErr);
      if (mapped?.kind === 'info') {
        setBannerInfo(mapped.text);
      } else if (mapped) {
        setBannerError(mapped.text);
      }
      setSearchParams({}, { replace: true });
    }
  }, [searchParams, setSearchParams, refreshUser]);

  useEffect(() => {
    if (otpCooldown <= 0) return;
    const timer = window.setInterval(() => {
      setOtpCooldown((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [otpCooldown]);

  function handleStartGoogleLink() {
    if (!methods || linkingGoogle) return;
    setBannerError(null);
    setBannerSuccess(null);
    setBannerInfo(null);

    if (!methods.googleEnabled) {
      setBannerInfo(
        'Liên kết Google chưa được bật trên máy chủ (thiếu cấu hình GOOGLE_OAUTH_CLIENT_ID / SECRET).',
      );
      return;
    }

    setLinkingGoogle(true);
    window.location.assign('/api/v1/auth/oauth/google/authorize?mode=link&redirect=%2Faccount');
  }

  async function handleConfirmUnlink(event: FormEvent) {
    event.preventDefault();
    if (unlinking) return;
    setBannerError(null);
    setBannerSuccess(null);

    if (!unlinkPassword) {
      setBannerError('Vui lòng nhập mật khẩu hiện tại để xác nhận hủy liên kết Google.');
      return;
    }

    setUnlinking(true);
    try {
      const updated = await unlinkGoogleAccount(unlinkPassword);
      setMethods(updated);
      setShowUnlinkBox(false);
      setUnlinkPassword('');
      setBannerSuccess('Đã hủy liên kết tài khoản Google. Bạn vẫn có thể đăng nhập bằng email và mật khẩu.');
      await refreshUser();
    } catch (err) {
      setBannerError(
        err instanceof ApiError
          ? err.message
          : 'Không thể hủy liên kết Google lúc này. Vui lòng thử lại.',
      );
    } finally {
      setUnlinking(false);
    }
  }

  async function handleSendOtpForPassword() {
    if (sendingOtp || otpCooldown > 0) return;
    setPasswordError(null);
    setPasswordSuccess(null);
    setSendingOtp(true);
    try {
      const res = await sendSetPasswordOtp();
      setOtpSent(true);
      setOtpCooldown(res.cooldownSeconds || 60);
      setPasswordSuccess(res.message);
    } catch (err) {
      setPasswordError(
        err instanceof ApiError ? err.message : 'Không thể gửi mã OTP lúc này. Vui lòng thử lại.',
      );
    } finally {
      setSendingOtp(false);
    }
  }

  async function handlePasswordSubmit(event: FormEvent) {
    event.preventDefault();
    if (!methods || savingPassword) return;
    setPasswordError(null);
    setPasswordSuccess(null);

    if (methods.hasPassword && !currentPassword) {
      setPasswordError('Vui lòng nhập mật khẩu hiện tại.');
      return;
    }
    if (!methods.hasPassword && !/^\d{6}$/.test(otpCode)) {
      setPasswordError('Vui lòng gửi và nhập đủ 6 chữ số mã OTP xác thực trước khi đặt mật khẩu.');
      return;
    }
    if (newPassword.length < 8) {
      setPasswordError('Mật khẩu mới phải có ít nhất 8 ký tự.');
      return;
    }
    if (confirmNewPassword !== newPassword) {
      setPasswordError('Mật khẩu xác nhận chưa khớp.');
      return;
    }

    setSavingPassword(true);
    try {
      await setOrChangeAccountPassword({
        currentPassword: methods.hasPassword ? currentPassword : undefined,
        otp: !methods.hasPassword ? otpCode : undefined,
        newPassword,
      });
      setCurrentPassword('');
      setNewPassword('');
      setConfirmNewPassword('');
      setOtpCode('');
      setOtpSent(false);
      setPasswordSuccess(
        methods.hasPassword
          ? 'Đổi mật khẩu thành công!'
          : 'Thiết lập mật khẩu thành công! Bây giờ bạn có thể đăng nhập bằng cả Google lẫn email và mật khẩu.',
      );
      await Promise.all([loadAuthMethods(), refreshUser()]);
    } catch (err) {
      setPasswordError(
        err instanceof ApiError
          ? err.message
          : 'Không thể cập nhật mật khẩu lúc này. Vui lòng thử lại.',
      );
    } finally {
      setSavingPassword(false);
    }
  }

  if (loading) {
    return <LoadingState label="Đang tải cài đặt bảo mật tài khoản..." />;
  }

  if (loadError || !methods) {
    return (
      <div className="section-stack">
        <ErrorAlert
          message={loadError ?? 'Không thể tải thông tin tài khoản.'}
          action={
            <button type="button" className="btn btn-secondary btn-sm" onClick={() => void loadAuthMethods()}>
              Thử lại
            </button>
          }
        />
      </div>
    );
  }

  return (
    <div className="section-stack">
      <div className="page-header">
        <div>
          <h1 className="page-title">Tài khoản &amp; Bảo mật</h1>
          <p className="page-subtitle">
            Quản lý các phương thức đăng nhập (Email/Mật khẩu và Google OAuth) gắn với cùng một tài khoản.
          </p>
        </div>
        <span className="pill pill-blue">
          <ShieldCheck size={14} />
          <span>ID #{methods.userId}</span>
        </span>
      </div>

      {bannerSuccess ? <SuccessAlert message={bannerSuccess} /> : null}
      {bannerInfo ? <InfoAlert message={bannerInfo} /> : null}
      {bannerError ? <ErrorAlert message={bannerError} /> : null}

      <div className="account-security-grid">
        {/* Card 1: Phương thức đăng nhập */}
        <section className="card account-card" aria-label="Phương thức đăng nhập">
          <div className="account-card-head">
            <h2 className="account-card-title">Phương thức đăng nhập</h2>
            <p className="account-card-desc">
              Một tài khoản có thể dùng đồng thời nhiều phương thức xác thực mà vẫn giữ nguyên toàn bộ môn học và tiến độ.
            </p>
          </div>

          <div className="account-profile-strip">
            {methods.avatarUrl ? (
              <img
                src={methods.avatarUrl}
                alt={methods.displayName}
                className="account-avatar"
                referrerPolicy="no-referrer"
              />
            ) : (
              <div className="account-avatar account-avatar-fallback" aria-hidden="true">
                {methods.displayName.slice(0, 1).toUpperCase()}
              </div>
            )}
            <div className="account-profile-meta">
              <div className="account-profile-name">{methods.displayName}</div>
              <div className="account-profile-email">
                <Mail size={13} />
                <span>{methods.email}</span>
                {methods.emailVerified ? (
                  <span className="pill pill-success">
                    <CheckCircle2 size={11} />
                    <span>Đã xác thực</span>
                  </span>
                ) : null}
              </div>
            </div>
          </div>

          <div className="provider-list">
            {/* LOCAL */}
            <div className="provider-row">
              <div className="provider-info">
                <div className="provider-icon-box">
                  <KeyRound size={17} />
                </div>
                <div>
                  <div className="provider-name">Email &amp; Mật khẩu (LOCAL)</div>
                  <div className="provider-sub">
                    {methods.hasPassword
                      ? `Đăng nhập bằng ${methods.email} và mật khẩu`
                      : 'Chưa thiết lập mật khẩu đăng nhập trực tiếp'}
                  </div>
                </div>
              </div>
              <span className={`pill ${methods.hasPassword ? 'pill-success' : 'pill-neutral'}`}>
                {methods.hasPassword ? 'Đang bật' : 'Chưa bật'}
              </span>
            </div>

            {/* GOOGLE */}
            <div className="provider-row">
              <div className="provider-info">
                <div className="provider-icon-box">
                  <Link2 size={17} />
                </div>
                <div>
                  <div className="provider-name">Google OAuth 2.0</div>
                  <div className="provider-sub">
                    {methods.googleLinked
                      ? `Đã liên kết${methods.googleEmail ? ` (${methods.googleEmail})` : ''}`
                      : 'Liên kết tài khoản Google để đăng nhập một chạm'}
                  </div>
                </div>
              </div>

              <div className="provider-actions">
                {methods.googleLinked ? (
                  <>
                    <span className="pill pill-success">Đã liên kết</span>
                    {methods.canUnlinkGoogle ? (
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        onClick={() => setShowUnlinkBox((prev) => !prev)}
                        disabled={unlinking}
                      >
                        <Unlink size={14} />
                        <span>Hủy liên kết</span>
                      </button>
                    ) : null}
                  </>
                ) : (
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={handleStartGoogleLink}
                    disabled={linkingGoogle}
                  >
                    {linkingGoogle ? (
                      <>
                        <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                        <span>Đang chuyển...</span>
                      </>
                    ) : (
                      <>
                        <Link2 size={14} />
                        <span>Liên kết Google</span>
                      </>
                    )}
                  </button>
                )}
              </div>
            </div>
          </div>

          {methods.googleLinked && !methods.canUnlinkGoogle ? (
            <WarningAlert message="Google hiện là phương thức đăng nhập duy nhất của bạn. Hãy thiết lập mật khẩu ở khung bên cạnh trước khi có thể hủy liên kết Google." />
          ) : null}

          {showUnlinkBox && methods.canUnlinkGoogle ? (
            <form className="unlink-confirm-box" onSubmit={handleConfirmUnlink}>
              <div className="unlink-confirm-title">Xác thực lại để hủy liên kết Google</div>
              <p className="field-hint" style={{ margin: 0 }}>
                Nhập mật khẩu hiện tại để xác nhận thao tác. Sau khi hủy, bạn vẫn đăng nhập bình thường bằng email và mật khẩu.
              </p>
              <div className="unlink-confirm-row">
                <input
                  type="password"
                  className="form-input form-input-sm"
                  placeholder="Nhập mật khẩu hiện tại"
                  value={unlinkPassword}
                  onChange={(e) => setUnlinkPassword(e.target.value)}
                  disabled={unlinking}
                  autoComplete="current-password"
                />
                <button type="submit" className="btn btn-danger-outline btn-sm" disabled={unlinking}>
                  {unlinking ? 'Đang hủy...' : 'Xác nhận hủy'}
                </button>
              </div>
            </form>
          ) : null}
        </section>

        {/* Card 2: Thiết lập / Đổi mật khẩu */}
        <section className="card account-card" aria-label="Quản lý mật khẩu">
          <div className="account-card-head">
            <h2 className="account-card-title">
              {methods.hasPassword ? 'Đổi mật khẩu' : 'Thiết lập mật khẩu đăng nhập'}
            </h2>
            <p className="account-card-desc">
              {methods.hasPassword
                ? 'Yêu cầu xác thực lại bằng mật khẩu hiện tại trước khi thay đổi.'
                : 'Tài khoản của bạn được tạo qua Google. Hãy xác thực qua mã OTP gửi về email để tạo mật khẩu, giúp bạn đăng nhập được bằng cả hai phương thức.'}
            </p>
          </div>

          {passwordSuccess ? <SuccessAlert message={passwordSuccess} /> : null}
          {passwordError ? <ErrorAlert message={passwordError} /> : null}

          <form className="form-stack" onSubmit={handlePasswordSubmit} noValidate>
            {methods.hasPassword ? (
              <div className="form-field">
                <label className="form-label" htmlFor="acct-current-password">
                  Mật khẩu hiện tại
                </label>
                <div className="input-wrap">
                  <input
                    id="acct-current-password"
                    type={showCurrentPassword ? 'text' : 'password'}
                    className="form-input form-input-sm with-right-icon"
                    placeholder="Nhập mật khẩu hiện tại"
                    value={currentPassword}
                    onChange={(e) => setCurrentPassword(e.target.value)}
                    disabled={savingPassword}
                    autoComplete="current-password"
                  />
                  <button
                    type="button"
                    className="input-eye-btn"
                    onClick={() => setShowCurrentPassword((prev) => !prev)}
                    aria-label={showCurrentPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                  >
                    {showCurrentPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                  </button>
                </div>
              </div>
            ) : (
              <div className="form-field">
                <div className="form-label-row">
                  <label className="form-label" htmlFor="acct-otp-0">
                    Mã OTP xác thực qua email
                  </label>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => void handleSendOtpForPassword()}
                    disabled={sendingOtp || otpCooldown > 0}
                  >
                    <RefreshCw size={13} />
                    <span>
                      {sendingOtp
                        ? 'Đang gửi...'
                        : otpCooldown > 0
                          ? `Gửi lại sau ${otpCooldown}s`
                          : otpSent
                            ? 'Gửi lại OTP'
                            : 'Gửi mã OTP'}
                    </span>
                  </button>
                </div>
                <OtpCodeInput
                  idPrefix="acct-otp"
                  value={otpCode}
                  onChange={setOtpCode}
                  disabled={savingPassword}
                />
                <span className="field-hint">
                  Mã OTP 6 chữ số sẽ gửi tới <strong>{methods.email}</strong> để xác minh trước khi tạo mật khẩu.
                </span>
              </div>
            )}

            <div className="form-field">
              <label className="form-label" htmlFor="acct-new-password">
                Mật khẩu mới
              </label>
              <div className="input-wrap">
                <input
                  id="acct-new-password"
                  type={showNewPassword ? 'text' : 'password'}
                  className="form-input form-input-sm with-right-icon"
                  placeholder="Tối thiểu 8 ký tự"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  disabled={savingPassword}
                  autoComplete="new-password"
                />
                <button
                  type="button"
                  className="input-eye-btn"
                  onClick={() => setShowNewPassword((prev) => !prev)}
                  aria-label={showNewPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                >
                  {showNewPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                </button>
              </div>
              <PasswordStrengthMeter password={newPassword} />
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="acct-confirm-password">
                Xác nhận mật khẩu mới
              </label>
              <input
                id="acct-confirm-password"
                type={showNewPassword ? 'text' : 'password'}
                className="form-input form-input-sm"
                placeholder="Nhập lại mật khẩu mới"
                value={confirmNewPassword}
                onChange={(e) => setConfirmNewPassword(e.target.value)}
                disabled={savingPassword}
                autoComplete="new-password"
              />
            </div>

            <button type="submit" className="btn btn-primary" disabled={savingPassword}>
              {savingPassword ? (
                <>
                  <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
                  <span>Đang lưu mật khẩu...</span>
                </>
              ) : (
                <span>{methods.hasPassword ? 'Cập nhật mật khẩu' : 'Thiết lập mật khẩu'}</span>
              )}
            </button>
          </form>
        </section>
      </div>
    </div>
  );
}
