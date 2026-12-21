import { useEffect, useRef } from 'react';

const selector = '[data-tip], .is-compact [data-rail-tip]';

export function TooltipLayer() {
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const tip = ref.current!;
    let timer = 0;
    let active: HTMLElement | null = null;
    function hide() {
      clearTimeout(timer);
      active = null;
      tip.hidden = true;
    }
    function show(event: Event) {
      if (event instanceof PointerEvent && event.pointerType === 'touch') return;
      const el = event.target instanceof Element ? event.target.closest<HTMLElement>(selector) : null;
      if (active === el || el?.closest('dialog')) return;
      hide();
      if (!el || (event.type === 'focusin' && !el.matches(':focus-visible'))) return;
      active = el;
      timer = window.setTimeout(() => {
        if (!el.isConnected) return;
        const rail = el.closest('.is-compact');
        tip.textContent = el.dataset.tip || el.dataset.railTip || '';
        tip.hidden = false;
        const r = el.getBoundingClientRect();
        const x = rail ? r.right + 10 : r.left + (r.width - tip.offsetWidth) / 2;
        const y = rail ? r.top + (r.height - tip.offsetHeight) / 2
          : r.top > tip.offsetHeight + 12 ? r.top - tip.offsetHeight - 8 : r.bottom + 8;
        tip.style.left = Math.max(6, Math.min(x, innerWidth - tip.offsetWidth - 12)) + 'px';
        tip.style.top = Math.max(6, Math.min(y, innerHeight - tip.offsetHeight - 6)) + 'px';
      }, 200);
    }
    function leave(event: FocusEvent | PointerEvent) {
      if (event.relatedTarget instanceof Node && active?.contains(event.relatedTarget)) return;
      hide();
    }
    const events = new AbortController();
    const options = { signal: events.signal };
    document.addEventListener('pointerover', show, options);
    document.addEventListener('pointerout', leave, options);
    document.addEventListener('focusin', show, options);
    document.addEventListener('focusout', leave, options);
    document.addEventListener('keydown', e => { if (e.key === 'Escape') hide(); }, options);
    document.addEventListener('pointerdown', hide, options);
    window.addEventListener('resize', hide, options);
    window.addEventListener('scroll', hide, { ...options, capture: true });
    return () => { hide(); events.abort(); };
  }, []);
  return <div ref={ref} hidden aria-hidden="true" className="ui-tooltip" />;
}
