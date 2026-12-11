import { UserPlus } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ApiError } from '../../../shared/api/httpClient';
import { ErrorAlert } from '../../../shared/components/Alerts';
import { AuthLayout } from '../../../shared/components/AuthLayout';
import { useAuth } from '../context/AuthContext';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setFormError(null);

    const localErrors: Record<string, string> = {};
    if (displayName.trim().length < 2) {
      localErrors.displayName = 'Tên hiển thị phải có ít nhất 2 ký tự.';
    }
    if (!email.trim() || !email.includes('@')) {
      localErrors.email = 'Vui lòng nhập email hợp lệ.';
    }
    if (password.length < 8) {
      localErrors.password = 'Mật khẩu phải có ít nhất 8 ký tự.';
    }
    if (confirmPassword !== password) {
      localErrors.confirmPassword = 'Mật khẩu nhập lại không khớp.';
    }

    if (Object.keys(localErrors).length > 0) {
      setFieldErrors(localErrors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      const created = await register({
        displayName: displayName.trim(),
        email: email.trim(),
        password,
      });
      navigate('/login', {
        replace: true,
        state: {
          registeredEmail: created.email,
          notice: 'Đăng ký tài khoản thành công. Hãy đăng nhập để bắt đầu tạo môn học ôn thi.',
        },
      });
    } catch (err) {
      if (err instanceof ApiError) {
        setFieldErrors(err.fieldErrors);
        setFormError(err.message);
      } else {
        setFormError('Không thể hoàn tất đăng ký. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Tạo tài khoản sinh viên"
      subtitle="Đăng ký nhanh để tổ chức môn học và chương ôn thi cá nhân trên TroLyOnThi."
      footer={
        <>
          Đã có tài khoản? <Link to="/login">Đăng nhập</Link>
        </>
      }
    >
      <form className="form-stack" onSubmit={handleSubmit} noValidate>
        {formError ? <ErrorAlert message={formError} /> : null}

        <div className="form-field">
          <label className="form-label" htmlFor="register-display-name">
            Tên hiển thị
          </label>
          <input
            id="register-display-name"
            type="text"
            autoComplete="name"
            className={`form-input${fieldErrors.displayName ? ' has-error' : ''}`}
            placeholder="Ví dụ: Nguyễn Minh Anh"
            value={displayName}
            onChange={(e) => setDisplayName(e.target.value)}
            disabled={submitting}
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
            className={`form-input${fieldErrors.email ? ' has-error' : ''}`}
            placeholder="minh.anh@student.edu.vn"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.email ? <span className="field-error">{fieldErrors.email}</span> : null}
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="register-password">
            Mật khẩu
          </label>
          <input
            id="register-password"
            type="password"
            autoComplete="new-password"
            className={`form-input${fieldErrors.password ? ' has-error' : ''}`}
            placeholder="Tối thiểu 8 ký tự"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.password ? (
            <span className="field-error">{fieldErrors.password}</span>
          ) : (
            <span className="field-hint">Nên kết hợp chữ hoa, chữ thường và chữ số.</span>
          )}
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="register-confirm-password">
            Nhập lại mật khẩu
          </label>
          <input
            id="register-confirm-password"
            type="password"
            autoComplete="new-password"
            className={`form-input${fieldErrors.confirmPassword ? ' has-error' : ''}`}
            placeholder="Nhập lại mật khẩu vừa tạo"
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.confirmPassword ? (
            <span className="field-error">{fieldErrors.confirmPassword}</span>
          ) : null}
        </div>

        <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
          {submitting ? (
            <>
              <span className="spinner spinner-sm spinner-light" aria-hidden="true" />
              <span>Đang tạo tài khoản...</span>
            </>
          ) : (
            <>
              <UserPlus size={16} />
              <span>Đăng ký tài khoản</span>
            </>
          )}
        </button>
      </form>
    </AuthLayout>
  );
}
