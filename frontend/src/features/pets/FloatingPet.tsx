import { useEffect, useLayoutEffect, useMemo, useRef, useState, type KeyboardEvent, type PointerEvent } from 'react';
import { useLocation } from 'react-router-dom';
import { dock, limit, panel, position, type Point } from './dock';
import { getStreak } from '../progress/useStudyStreak';
import type { Edge, Pet } from './petApi';
import { PetArt } from './PetArt';
import { PetChat } from './PetChat';

function viewport() {
  const width = document.documentElement.clientWidth;
  const height = window.visualViewport?.height ?? window.innerHeight;
  return { width, height, size: width <= 640 ? 68 : 92 };
}

const directions: Record<string, Edge> = {
  ArrowLeft: 'left', ArrowRight: 'right', ArrowUp: 'top', ArrowDown: 'bottom',
};

interface Props {
  pet: Pet;
  busy: boolean;
  edit: () => void;
  save: (value: Pet) => Promise<void>;
}

export function FloatingPet({ pet, busy, edit, save }: Props) {
  const { pathname } = useLocation();
  const [screen, setScreen] = useState(viewport);
  const compact = pet.edge === 'top' && screen.width <= 480;
  const box = useMemo(() => compact ? { ...screen, size: 48 } : screen, [compact, screen]);
  const [open, setOpen] = useState(false);
  const [visited, setVisited] = useState(false);
  const [thinking, setThinking] = useState(false);
  const [sleep, setSleep] = useState(false);
  const [message, setMessage] = useState('');
  const [reaction, setReaction] = useState<'happy' | 'streak' | 'reminder'>('happy');
  const [point, setPoint] = useState<Point>();
  const [shift, setShift] = useState<number>();
  const button = useRef<HTMLButtonElement>(null);
  const drag = useRef<{ id: number; start: Point; origin: Point; moved: boolean } | null>(null);
  const blocked = useRef(false);
  const pinned = position({ ...pet, percent: shift ?? pet.percent }, box);
  const current = point ?? pinned;

  useEffect(() => {
    const resize = () => setScreen(viewport());
    window.addEventListener('resize', resize);
    window.visualViewport?.addEventListener('resize', resize);
    return () => {
      window.removeEventListener('resize', resize);
      window.visualViewport?.removeEventListener('resize', resize);
    };
  }, []);

  // Leave primary controls, navigation and form fields usable at the chosen edge.
  useLayoutEffect(() => {
    function adjust() {
      if (pet.edge === 'top') {
        const items = Array.from(document.querySelectorAll('.mobile-bar > *'), el => el.getBoundingClientRect());
        const slots = items.slice(1).flatMap((item, i) => {
          const start = items[i].right;
          const end = item.left - box.size;
          if (item.bottom <= 0 || end < start) return [];
          const x = Math.min(end, Math.max(start, (box.width - box.size) * pet.percent / 100));
          return [100 * x / (box.width - box.size)];
        });
        if (slots.length) {
          setShift(slots.sort((a, b) => Math.abs(a - pet.percent) - Math.abs(b - pet.percent))[0]);
          return;
        }
      }
      // Prefer nearby space over jumping to the other end of a text-heavy page.
      const offsets = [0, -6, 6, -12, 12, -18, 18, -24, 24, -36, 36, -48, 48];
      let fallback: number | undefined;
      const free = offsets.map(d => pet.percent + d).find(percent => {
        if (percent < 0 || percent > 100) return false;
        if (fallback !== undefined && Math.abs(percent - pet.percent) > 12) return false;
        const { x, y } = position({ ...pet, percent }, box);
        let coversText = false;
        for (const dy of [0.15, 0.5, 0.85]) for (const dx of [0.15, 0.5, 0.85]) {
          for (const el of document.elementsFromPoint(x + box.size * dx, y + box.size * dy)) {
            if (el.closest('.pet-widget, .app-toast')) continue;
            if (el.closest('button, a, input, select, textarea, [role="button"], [contenteditable=true]')) return false;
            if (el.matches('p, h1, h2, h3, label')) coversText = true;
          }
        }
        fallback ??= percent;
        return !coversText;
      });
      setShift(free ?? fallback);
    }
    adjust();
    let timer = window.setTimeout(adjust, 300);
    const schedule = () => {
      clearTimeout(timer);
      timer = window.setTimeout(adjust, 150);
    };
    window.addEventListener('scroll', schedule, true);
    return () => {
      clearTimeout(timer);
      window.removeEventListener('scroll', schedule, true);
    };
  }, [pet, box, pathname]);

  useEffect(() => {
    let idle: number;
    let reminder: number;
    let clear: number;
    let lastActivity = 0;
    const controller = new AbortController();
    function wake() {
      if (Date.now() - lastActivity < 1000) return;
      lastActivity = Date.now();
      setSleep(false);
      clearTimeout(idle);
      idle = window.setTimeout(() => setSleep(true), 60000);
    }
    function say(text: string, pose: typeof reaction) {
      setReaction(pose);
      setMessage(text);
      clearTimeout(clear);
      clear = window.setTimeout(() => setMessage(''), 4000);
    }
    function celebrate() {
      say('Bạn đã hoàn thành một hoạt động học!', 'happy');
      getStreak(controller.signal).then(s => {
        if (s.studiedToday && s.current > 1) say('Tuyệt lắm! ' + s.current + ' ngày học liên tiếp.', 'streak');
      }).catch(() => {});
    }
    wake();
    // A local study break only. Scheduled lesson reminders belong to T41.
    reminder = window.setTimeout(() => {
      if (!document.hidden) say('Bạn đã mở trang học 25 phút. Nghỉ mắt một chút nhé!', 'reminder');
    }, 25 * 60000);
    window.addEventListener('pointermove', wake);
    window.addEventListener('keydown', wake);
    window.addEventListener('study-completed', celebrate);
    return () => {
      controller.abort();
      clearTimeout(clear);
      clearTimeout(idle);
      clearTimeout(reminder);
      window.removeEventListener('pointermove', wake);
      window.removeEventListener('keydown', wake);
      window.removeEventListener('study-completed', celebrate);
    };
  }, []);

  useEffect(() => {
    setOpen(false);
    setVisited(false);
  }, [pathname]);

  function close() {
    setOpen(false);
    button.current?.focus({ preventScroll: true });
  }

  function toggle() {
    setMessage('');
    setVisited(true);
    setOpen(value => !value);
  }

  function start(e: PointerEvent<HTMLButtonElement>) {
    if (!e.isPrimary || e.button !== 0) return;
    blocked.current = false;
    if (busy) return;
    drag.current = { id: e.pointerId, start: { x: e.clientX, y: e.clientY }, origin: current, moved: false };
    e.currentTarget.setPointerCapture(e.pointerId);
  }

  function move(e: PointerEvent<HTMLButtonElement>) {
    const d = drag.current;
    if (!d || d.id !== e.pointerId) return;
    const dx = e.clientX - d.start.x;
    const dy = e.clientY - d.start.y;
    if (!d.moved && Math.hypot(dx, dy) < 5) return;
    d.moved = true;
    blocked.current = true;
    setOpen(false);
    setPoint(limit({ x: d.origin.x + dx, y: d.origin.y + dy }, box));
  }

  function finish(e: PointerEvent<HTMLButtonElement>) {
    const d = drag.current;
    if (!d || d.id !== e.pointerId) return;
    drag.current = null;
    if (d.moved) {
      const end = limit({ x: d.origin.x + e.clientX - d.start.x, y: d.origin.y + e.clientY - d.start.y }, box);
      const snap = dock(end, box);
      setPoint(position(snap, box));
      void save({ ...pet, ...snap }).finally(() => setPoint(undefined));
    } else if (e.pointerType === 'touch') {
      // Touch browsers may omit the synthesized click immediately after a drag.
      blocked.current = true;
      toggle();
    }
  }

  function keyboard(e: KeyboardEvent<HTMLButtonElement>) {
    if (e.key === 'Escape') close();
    const edge = directions[e.key];
    if (!edge) return;
    e.preventDefault();
    if (busy) return;
    const parallel = (edge === 'top' || edge === 'bottom') !== (pet.edge === 'top' || pet.edge === 'bottom');
    if (!e.shiftKey && parallel) {
      const change = edge === 'top' || edge === 'left' ? -10 : 10;
      const next = compact ? (change < 0 ? 0 : 100) : Math.round(shift ?? pet.percent) + change;
      void save({ ...pet, percent: Math.max(0, Math.min(100, next)) });
    } else {
      void save({ ...pet, edge, percent: 50 });
    }
  }

  const pose = point ? 'drag' : thinking ? 'thinking' : message ? reaction : sleep && !open ? 'sleep' : 'idle';
  const label = 'Trò chuyện với ' + pet.name;
  return <div className="pet-widget">
    <button ref={button} type="button" className="pet-float" data-pose={pose} aria-label={label} data-compact={compact}
      data-near-toast={current.y < 105 && current.x + box.size > box.width - 404}
      aria-expanded={open} aria-describedby="pet-help" title={label + ' · Kéo để đổi cạnh'}
      style={{ left: current.x, top: current.y, width: box.size, height: box.size }}
      onPointerDown={start} onPointerMove={move} onPointerUp={finish}
      onLostPointerCapture={() => { if (drag.current) { drag.current = null; setPoint(undefined); } }}
      onKeyDown={keyboard} onClick={event => {
        if (event.detail && blocked.current) return;
        toggle();
      }}>
      <PetArt pet={pet} />
      <span>{thinking ? '•••' : pose === 'sleep' ? 'Zzz' : pet.name}</span>
    </button>
    <span id="pet-help" hidden>Dùng phím mũi tên để di chuyển dọc cạnh. Shift và mũi tên để chọn cạnh.</span>
    {message && !open && !point && <div className="pet-speech" role="status"
      style={{ height: 'auto',
        top: current.y > 124 ? current.y - 110 : current.y + box.size + 6,
        left: Math.max(8, Math.min(box.width - 236, current.x - 64)), width: 228 }}>{message}</div>}
    {visited && <PetChat key={pathname} open={open} pet={pet} style={panel(current, box)}
      close={close} thinking={setThinking} edit={() => { close(); edit(); }} />}
  </div>;
}
