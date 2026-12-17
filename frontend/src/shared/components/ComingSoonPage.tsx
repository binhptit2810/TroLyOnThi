import { Clock, Sparkles } from 'lucide-react';
import { Link } from 'react-router-dom';

interface ComingSoonPageProps {
  art?: 'book' | 'mascot' | 'timer' | 'chart' | 'check' | 'note';
  related?: { to: string; label: string };
  title: string;
  subtitle: string;
  phaseNote: string;
  backTo: string;
  backLabel: string;
}

export function ComingSoonPage({
  art = 'book',
  related,
  title,
  subtitle,
  phaseNote,
  backTo,
  backLabel,
}: ComingSoonPageProps) {
  return (
    <div className="section-stack">
      <div className={`page-header banner-${art} tint-${art}`}>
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
        <h2 className="state-title">Tính năng {title.toLowerCase()} sắp ra mắt</h2>
        <p className="state-desc">{phaseNote}</p>

        <div className="panel-head-actions" style={{ marginTop: 14 }}>
          {related && <Link className="btn btn-secondary" to={related.to}>{related.label}</Link>}
          <Link to={backTo} className="btn btn-primary">
            {backLabel}
          </Link>
        </div>
      </section>
    </div>
  );
}
