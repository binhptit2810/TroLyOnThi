import { GraduationCap } from 'lucide-react';
import type { ReactNode } from 'react';

interface AuthLayoutProps {
  title: string;
  subtitle: string;
  children: ReactNode;
  footer?: ReactNode;
}

export function AuthLayout({ title, subtitle, children, footer }: AuthLayoutProps) {
  return (
    <div className="auth-shell">
      <div className="auth-header">
        <div className="auth-brand">
          <span className="brand-mark">
            <GraduationCap size={20} />
          </span>
          <span className="auth-brand-title">TroLyOnThi</span>
          <span className="brand-sub">CohortPrep</span>
        </div>
        <p className="auth-tagline">Nền tảng ôn thi theo lớp học phần dành cho sinh viên</p>
      </div>

      <main className="auth-card">
        <h1 className="auth-card-title">{title}</h1>
        <p className="auth-card-subtitle">{subtitle}</p>
        {children}
      </main>

      {footer ? <div className="auth-footer-note">{footer}</div> : null}
    </div>
  );
}
