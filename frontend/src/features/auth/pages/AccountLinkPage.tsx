import { Eye, EyeOff, Link2, ShieldAlert } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert, WarningAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { LoadingState } from '../../../shared/components/States';
import { fetchLinkChallengeInfo } from '../api/authApi';
import { useAuth } from '../context/AuthContext';
import type { LinkChallengeInfo } from '../types';

export function AccountLinkPage() {
  const { completeAccountLink } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const linkToken = searchParams.get('token')?.trim() ?? '';

  const [info, setInfo] = useState<LinkChallengeInfo | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!linkToken) {
      setLoadError('Đường dẫn xác minh liên kết tài khoản không hợp lệ hoặc đã thiếu mã xác nhận.');
      setLoading(false);
      return;
    }

    const controller = new AbortController();
    setLoading(true);
    setLoadError(null);

    fetchLinkChallengeInfo(linkToken, controller.signal)
      .then((data) => {
        setInfo(data);
      })
      .catch((err) => {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setLoadError(
          err instanceof ApiError
            ? err.message
            : 'Yêu cầu liên kết tài khoản không tồn tại hoặc đã hết hạn. Vui lòng đăng nhập lại bằng Google.',
        );
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      });

    return () => controller.abort();
  }, [linkToken]);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (submitting || !linkToken) return;
    setFormError(null);

    if (!password) {
      setFormError('Vui lòng nhập mật khẩu hiện tại để xác minh quyền sở hữu tài khoản.');
      return;
    }

    setSubmitting(true);
    try {
      await completeAccountLink({ linkToken, password });
      navigate('/overview', { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setFormError(err.message);
      } else {
        setFormError('Không thể xác minh liên kết lúc này. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Xác minh liên kết tài khoản"
      subtitle="Xác nhận quyền sở hữu tài khoản hiện tại trước khi liên kết với Google."
      initialSlide={2}
      footer={
        <span>
          Muốn dùng tài khoản khác? <Link to="/login">Quay lại đăng nhập</Link>
        </span>
      }
    >
      {loading ? (
        <LoadingState label="Đang kiểm tra yêu cầu liên kết tài khoản..." />
      ) : loadError || !info ? (
        <div className="form-stack auth-split-form">
          <ErrorAlert
            message={
              loadError ??
              'Yêu cầu liên kết tài khoản đã hết hạn hoặc đã được sử dụng. Vui lòng thử lại.'
            }
          />
          <Link to="/login" className="btn btn-primary btn-full auth-submit-btn">
            Quay lại trang đăng nhập
          </Link>
        </div>
      ) : (
        <form className="form-stack auth-split-form" onSubmit={handleSubmit} noValidate>
          <div className="verify-mail-banner">
            <span className="verify-mail-icon" aria-hidden="true">
              <Link2 size={19} />
            </span>
            <div className="verify-mail-copy">
              <div className="verify-mail-label">Tài khoản cần xác minh liên kết Google:</div>
              <strong className="verify-mail-address">{info.email}</strong>
            </div>
          </div>

          {!info.targetEmailVerified ? (
            <WarningAlert message={info.message} />
          ) : (
            <div className="account-link-note">
              <ShieldAlert size={16} aria-hidden="true" />
              <span>{info.message}</span>
            </div>
          )}

          {formError ? <ErrorAlert message={formError} /> : null}

          <div className="form-field">
            <label className="form-label" htmlFor="link-password">
              Mật khẩu hiện tại của tài khoản
            </label>
            <div className="input-wrap">
              <input
                id="link-password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="current-password"
                className="form-input auth-input with-right-icon"
                placeholder="Nhập mật khẩu bạn đã đăng ký"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                disabled={submitting}
              />
              <button
                type="button"
                className="input-eye-btn"
                onClick={() => setShowPassword((prev) => !prev)}
                aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
              >
                {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
              </button>
            </div>
            <span className="field-hint">
              Sau khi liên kết thành công, bạn sẽ giữ nguyên toàn bộ môn học, chương và có thể đăng
              nhập bằng cả mật khẩu lẫn Google.
            </span>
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
                  <span>Đang xác minh &amp; liên kết...</span>
                </>
              ) : (
                <span>Xác minh &amp; Liên kết Google</span>
              )}
            </button>
          </div>
        </form>
      )}
    </AuthLayout>
  );
}
