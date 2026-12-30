import { BookOpen, Check, ChevronDown, CircleCheck, Clock3, Files, RefreshCw, Trophy } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import type { Streak } from '../progress/useStudyStreak';
import './studyStreak.css';

const weekdays = ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7'];

function StudyWeek({ today, lastSevenDays }: Streak) {
  // Parse ISO dates as calendar days, without converting them to the device time zone.
  const end = Date.parse(today + 'T00:00:00Z');
  return <ol className="streak-days" aria-label="Hoạt động học trong 7 ngày gần nhất">
    {Array.from({ length: 7 }, (_, i) => {
      const date = new Date(end - (6 - i) * 86_400_000);
      const iso = date.toISOString().slice(0, 10);
      const done = lastSevenDays.includes(iso);
      const current = iso === today;
      const label = iso.split('-').reverse().join('/') + (done ? ' · Đã học' : ' · Chưa học');
      return <li key={iso} title={label} data-studied={done} aria-current={current ? 'date' : undefined}>
        <span>{current ? 'Hôm nay' : weekdays[date.getUTCDay()]}</span>
        <time dateTime={iso} aria-label={label}>
          {date.getUTCDate()}
          {done && <Check aria-hidden="true" size={16} strokeWidth={3.5} />}
        </time>
      </li>;
    })}
  </ol>;
}

function StreakFlame() {
  return <svg viewBox="0 0 54 64" className="streak-flame" aria-hidden="true" width="48" height="56">
    <path fill="#ff8955" stroke="currentColor" strokeWidth="2.5" strokeLinejoin="round"
      d="M12 23Q14 30 17 30Q14 13 30 3Q28 17 42 25C71 65 1 77 4 39Q5 30 12 23Z" />
    <path fill="var(--sun)" d="M16 46Q17 40 28 32Q27 39 34 43C47 62 11 64 16 46Z" />
  </svg>;
}

interface Props {
  streak?: Streak;
  failed: boolean;
  refresh: () => void;
}

export function StudyStreakCard({ streak, failed, refresh }: Props) {
  const [expanded, setExpanded] = useState(false);
  if (failed) return <section className="card streak-card streak-error" role="alert">
    <span>Chưa tải được chuỗi ngày học.</span>
    <button type="button" className="btn btn-secondary btn-sm" onClick={refresh}><RefreshCw size={16} /> Thử lại</button>
  </section>;
  if (!streak) return <section className="card streak-card streak-loading" role="status" aria-label="Đang tải chuỗi ngày học">
    <i /><i /><i />
  </section>;

  const { current, best, studiedToday } = streak;
  const goal = studiedToday ? 'Đã học hôm nay' : current ? 'Giữ chuỗi hôm nay' : best ? 'Bắt đầu chuỗi mới' : 'Bắt đầu chuỗi';
  return <section className="card streak-card" aria-label="Chuỗi ngày học">
    <div className="streak-summary" aria-live="polite">
      <StreakFlame />
      <div>
        <h2>{current} ngày liên tiếp</h2>
        <p><Trophy aria-hidden="true" size={16} /> Kỷ lục · {best} ngày</p>
      </div>
    </div>
    <StudyWeek {...streak} />
    <button type="button" className="streak-goal" aria-expanded={expanded} aria-controls="streak-guide"
      data-studied={studiedToday} onClick={() => setExpanded(value => !value)}>
        {studiedToday ? <CircleCheck size={18} /> : <Clock3 size={18} />}
        {goal}
        <ChevronDown size={16} />
    </button>
    <div className="streak-guide" id="streak-guide" hidden={!expanded}>
      <div>
        <h3>{studiedToday ? 'Hôm nay đã được tính. Hẹn bạn ngày mai!' : 'Hoàn thành một trong hai việc hôm nay'}</h3>
        <p>Lưu nội dung mới cho bài học hoặc nộp đề sau khi chọn ít nhất một đáp án.</p>
        <p>Mỗi ngày chỉ tính một lần theo giờ Việt Nam. Nghỉ trọn một ngày sẽ ngắt chuỗi, kỷ lục vẫn được giữ.</p>
      </div>
      <div className="streak-actions">
        <Link className="btn btn-secondary btn-sm" to="/courses"><BookOpen size={16} /> Môn học</Link>
        <Link className="btn btn-primary btn-sm" to="/question-bank"><Files size={16} /> Kho đề</Link>
      </div>
    </div>
  </section>;
}
