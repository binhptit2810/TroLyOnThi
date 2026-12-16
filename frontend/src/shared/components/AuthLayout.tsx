import { GraduationCap } from 'lucide-react';
import { useEffect, useState, type ReactNode } from 'react';
import AnimatedContent from './AnimatedContent';
import Aurora from './Aurora';
import BlurText from './BlurText';
import ClickSpark from './ClickSpark';

interface HeroSlide {
  lines: [string, string, string, string];
}

const DEFAULT_HERO_SLIDES: HeroSlide[] = [
  {
    lines: [
      'Quản lý môn học theo chương,',
      'Sinh câu hỏi trắc nghiệm bằng AI,',
      'Luyện tập cùng lớp học phần,',
      'Và tự tin chinh phục mọi kỳ thi!',
    ],
  },
  {
    lines: [
      'Lưu trữ bài giảng có hệ thống,',
      'Tự động gom sổ câu làm sai,',
      'Theo dõi tiến độ từng chương,',
      'Ôn tập thông minh mỗi ngày!',
    ],
  },
  {
    lines: [
      'Tạo lớp học phần bằng mã mời,',
      'Chia sẻ bộ đề đã kiểm duyệt,',
      'Cùng bạn bè luyện đề mỗi tối,',
      'Sẵn sàng bứt phá điểm số!',
    ],
  },
];

interface AuthLayoutProps {
  title: string;
  subtitle: string;
  children: ReactNode;
  footer?: ReactNode;
  initialSlide?: number;
}

export function AuthLayout({
  title,
  subtitle,
  children,
  footer,
  initialSlide = 0,
}: AuthLayoutProps) {
  const [activeSlide, setActiveSlide] = useState(
    initialSlide % DEFAULT_HERO_SLIDES.length,
  );

  useEffect(() => {
    const timer = window.setInterval(() => {
      if (document.hidden) return;
      setActiveSlide((prev) => (prev + 1) % DEFAULT_HERO_SLIDES.length);
    }, 6500);
    return () => window.clearInterval(timer);
  }, [activeSlide]);

  const currentSlide = DEFAULT_HERO_SLIDES[activeSlide];

  return (
    <ClickSpark
      sparkColor={['#2563eb', '#38bdf8', '#60a5fa']}
      sparkSize={8}
      sparkRadius={16}
      sparkCount={8}
      duration={360}
      shape="streak"
      className="auth-click-spark-root"
      style={{ height: 'auto' }}
    >
      <div className="auth-split-shell">
        {/* Cột trái: Editorial Hero Panel + React Bits Aurora & BlurText */}
        <aside className="auth-hero-panel" aria-label="Giới thiệu Trợ lý ôn thi">
          <div className="auth-hero-overlay" aria-hidden="true" />
          <div className="auth-hero-aurora" aria-hidden="true">
            <Aurora
              colorStops={['#22d3ee', '#3b82f6', '#8b5cf6']}
              amplitude={1.05}
              blend={0.58}
              speed={0.62}
              height={0.62}
              opacity={0.72}
              mouseInteraction
              intro
            />
          </div>

          <div className="auth-hero-content">
            <AnimatedContent
              trigger="mount"
              distance={14}
              duration={0.5}
              ease="power3.out"
              initialOpacity={0}
            >
              <div className="auth-hero-brand">
                <span className="auth-hero-brand-icon" aria-hidden="true">
                  <GraduationCap size={20} />
                </span>
                <span className="auth-hero-brand-name">Trợ lý ôn thi.</span>
              </div>
            </AnimatedContent>

            <div className="auth-hero-copy">
              <div
                className="auth-hero-headline"
                role="heading"
                aria-level={2}
                key={activeSlide}
              >
                {currentSlide.lines.map((line, index) => (
                  <BlurText
                    key={`${activeSlide}-${index}`}
                    text={line}
                    animateBy="words"
                    direction="bottom"
                    trigger="load"
                    delay={38}
                    stepDuration={0.32}
                    blur={7}
                    distance={16}
                    className="auth-hero-headline-line"
                  />
                ))}
              </div>
              <div
                className="auth-hero-rule"
                key={`rule-${activeSlide}`}
                aria-hidden="true"
              />
            </div>
          </div>

          <div
            className="auth-hero-dots"
            role="tablist"
            aria-label="Điểm nổi bật của Trợ lý ôn thi"
          >
            {DEFAULT_HERO_SLIDES.map((_, idx) => (
              <button
                key={idx}
                type="button"
                role="tab"
                aria-selected={idx === activeSlide}
                aria-label={`Xem giới thiệu ${idx + 1}`}
                className={`auth-hero-dot${idx === activeSlide ? ' is-active' : ''}`}
                onClick={() => setActiveSlide(idx)}
              />
            ))}
          </div>
        </aside>

        {/* Cột phải: Form nền trắng tinh gọn + React Bits BlurText & AnimatedContent */}
        <main className="auth-form-panel">
          <div className="auth-form-inner">
            <div className="auth-mobile-brand">
              <span className="brand-mark" aria-hidden="true">
                <GraduationCap size={19} />
              </span>
              <span className="auth-mobile-brand-name">Trợ lý ôn thi.</span>
            </div>

            <header className="auth-form-head">
              <div className="auth-form-title" role="heading" aria-level={1}>
                <BlurText
                  key={title}
                  text={title}
                  animateBy="words"
                  direction="top"
                  trigger="load"
                  delay={55}
                  stepDuration={0.3}
                  blur={6}
                  distance={14}
                  className="auth-form-title-blur"
                />
              </div>
              <AnimatedContent
                trigger="mount"
                distance={10}
                duration={0.45}
                delay={0.12}
                ease="power2.out"
                initialOpacity={0}
              >
                <p className="auth-form-subtitle">{subtitle}</p>
              </AnimatedContent>
            </header>

            <AnimatedContent
              trigger="mount"
              distance={18}
              duration={0.52}
              delay={0.08}
              blur={3}
              ease="power3.out"
              initialOpacity={0}
            >
              {children}
            </AnimatedContent>

            {footer ? (
              <AnimatedContent
                trigger="mount"
                distance={10}
                duration={0.45}
                delay={0.22}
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
