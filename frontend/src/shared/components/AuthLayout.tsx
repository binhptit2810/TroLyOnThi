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
      <div className="auth-column">
        <div className="auth-brand">
          <span className="brand-mark brand-mark-lg" aria-hidden="true">
            <GraduationCap size={22} />
          </span>
          <span className="auth-brand-title">Trợ lý ôn thi</span>
        </div>

        <main className="auth-card">
          <div className="auth-card-head">
            <h1 className="auth-card-title">{title}</h1>
            <p className="auth-card-subtitle">{subtitle}</p>
          </div>

          {children}

          {footer ? <div className="auth-card-divider">{footer}</div> : null}
        </main>
      </div>
    </div>
  );
}
