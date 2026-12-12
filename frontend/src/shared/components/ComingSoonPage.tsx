import { Clock, Sparkles } from 'lucide-react';
import { Link } from 'react-router-dom';

const ROADMAP = [
  { label: 'Môn học & Chương', done: true },
  { label: 'Lớp học phần', done: false },
  { label: 'Kho câu hỏi', done: false },
  { label: 'Sinh đề AI', done: false },
  { label: 'Lượt làm bài', done: false },
  { label: 'Sổ câu sai', done: false },
  { label: 'Ôn tập chung', done: false },
];

interface ComingSoonPageProps {
  title: string;
  subtitle: string;
  phaseNote: string;
  backTo: string;
  backLabel: string;
}

export function ComingSoonPage({
  title,
  subtitle,
  phaseNote,
  backTo,
  backLabel,
}: ComingSoonPageProps) {
  return (
    <div className="section-stack">
      <div className="page-header">
        <div>
          <h1 className="page-title">{title}</h1>
          <p className="page-subtitle">{subtitle}</p>
        </div>
        <span className="pill pill-blue">
          <Clock size={14} />
          <span>Sắp ra mắt</span>
        </span>
      </div>

      <section className="state-card state-card-solid">
        <div className="state-icon">
          <Sparkles size={24} />
        </div>
        <span className="pill pill-blue">Đang trong lộ trình phát triển</span>
        <h2 className="state-title">Tính năng {title.toLowerCase()} sắp ra mắt</h2>
        <p className="state-desc">{phaseNote}</p>

        <div className="roadmap-steps" aria-label="Lộ trình phát triển">
          {ROADMAP.map((step) => (
            <span
              key={step.label}
              className={`roadmap-chip${step.done ? ' active' : ''}`}
            >
              {step.label}
            </span>
          ))}
        </div>

        <div style={{ marginTop: 14 }}>
          <Link to={backTo} className="btn btn-primary">
            {backLabel}
          </Link>
        </div>
      </section>
    </div>
  );
}
