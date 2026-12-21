import { type ReactNode } from 'react';
import AnimatedContent from './AnimatedContent';
import Aurora from './Aurora';
import BlurText from './BlurText';
import ClickSpark from './ClickSpark';

const introductions = {
  login: ['Học tiếp nhé!', 'Mở lại môn học của bạn hoặc tham gia lớp để ôn tập cùng bạn bè.'],
  register: ['Bắt đầu từ một bài học nhỏ.', 'Sắp xếp bài học theo buổi và cùng bạn bè chuẩn bị cho kỳ thi.'],
};

interface AuthLayoutProps {
  title: string;
  subtitle: string;
  children: ReactNode;
  footer?: ReactNode;
  variant?: 'login' | 'register' | 'verify';
}

export function AuthLayout({
  title,
  subtitle,
  children,
  footer,
  variant = 'verify',
}: AuthLayoutProps) {
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const intro = variant === 'verify' ? null : introductions[variant];

  return (
    <ClickSpark
      sparkColor={['#2563eb', '#38bdf8', '#60a5fa']}
      sparkSize={8}
      sparkRadius={16}
      sparkCount={8}
      duration={220}
      shape="streak"
      className="auth-click-spark-root"
      style={{ height: 'auto' }}
    >
      <div className={intro ? 'auth-split-shell' : 'auth-split-shell auth-verify'}>
        {intro && (
          <aside className="auth-hero-panel" aria-label="Trợ lý ôn thi">
            <div className="auth-hero-aurora" aria-hidden="true">
              <Aurora colorStops={['#ffaf40', '#fff9ac', '#ffce54']} opacity={0.35} speed={0.5} />
            </div>
            <div className="auth-hero-brand">
              <img src="/hoc-vui/brand.svg" width="36" height="36" alt="" />
              Trợ lý ôn thi
            </div>
            <AnimatedContent trigger="mount" distance={16} duration={0.2}>
              <img className="auth-mascot" src="/hoc-vui/mascot.svg" alt="" />
              <h2>{intro[0]}</h2>
              <p>{intro[1]}</p>
            </AnimatedContent>
          </aside>
        )}
        <main className="auth-form-panel">
          <div className="auth-form-inner">
            <div className="auth-mobile-brand">
              <img src={intro ? '/hoc-vui/brand.svg' : '/hoc-vui/mascot.svg'} width={intro ? 34 : 92} alt="" />
              <span className="auth-mobile-brand-name">Trợ lý ôn thi</span>
            </div>

            <header className="auth-form-head">
              <div className="auth-form-title" role="heading" aria-level={1}>
                {reducedMotion ? title : <BlurText
                  key={title}
                  text={title}
                  animateBy="words"
                  direction="top"
                  trigger="load"
                  delay={10}
                  stepDuration={0.1}
                  blur={1}
                  distance={5}
                  className="auth-form-title-blur"
                />}
              </div>
              <AnimatedContent
                trigger="mount"
                distance={10}
                duration={0.2}
                delay={0.03}
                ease="power2.out"
                initialOpacity={0}
              >
                <p className="auth-form-subtitle">{subtitle}</p>
              </AnimatedContent>
            </header>

            <AnimatedContent
              trigger="mount"
              distance={18}
              duration={0.2}
              delay={0.03}
              ease="power3.out"
              initialOpacity={0}
            >
              {children}
            </AnimatedContent>

            {footer ? (
              <AnimatedContent
                trigger="mount"
                distance={10}
                duration={0.2}
                delay={0.03}
                ease="power2.out"
                initialOpacity={0}
              >
                <div className="auth-form-footer">{footer}</div>
              </AnimatedContent>
            ) : null}
          </div>
        </main>
      </div>
    </ClickSpark>
  );
}
