import { GraduationCap } from 'lucide-react';
import { useEffect, useState, type ReactNode } from 'react';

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
      setActiveSlide((prev) => (prev + 1) % DEFAULT_HERO_SLIDES.length);
    }, 6500);
    return () => window.clearInterval(timer);
  }, []);

  const currentSlide = DEFAULT_HERO_SLIDES[activeSlide];

  return (
    <div className="auth-split-shell">
      {/* Cột trái: Editorial Hero Panel lấy cảm hứng split-screen */}
      <aside className="auth-hero-panel" aria-label="Giới thiệu Trợ lý ôn thi">
        <div className="auth-hero-overlay" aria-hidden="true" />

        <div className="auth-hero-content">
          <div className="auth-hero-brand">
            <span className="auth-hero-brand-icon" aria-hidden="true">
              <GraduationCap size={20} />
            </span>
            <span className="auth-hero-brand-name">Trợ lý ôn thi.</span>
          </div>

          <div className="auth-hero-copy">
            <h2 className="auth-hero-headline" key={activeSlide}>
              {currentSlide.lines.map((line, index) => (
                <span key={index} className="auth-hero-headline-line">
                  {line}
                </span>
              ))}
            </h2>
            <div className="auth-hero-rule" aria-hidden="true" />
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

      {/* Cột phải: Form nền trắng tinh gọn */}
      <main className="auth-form-panel">
        <div className="auth-form-inner">
          <div className="auth-mobile-brand">
            <span className="brand-mark" aria-hidden="true">
              <GraduationCap size={19} />
            </span>
            <span className="auth-mobile-brand-name">Trợ lý ôn thi.</span>
          </div>

          <header className="auth-form-head">
            <h1 className="auth-form-title">{title}</h1>
            <p className="auth-form-subtitle">{subtitle}</p>
          </header>

          {children}

          {footer ? <div className="auth-form-footer">{footer}</div> : null}
        </div>
      </main>
    </div>
  );
}
