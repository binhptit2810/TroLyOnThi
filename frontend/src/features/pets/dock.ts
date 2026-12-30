import type { Edge, Pet } from './petApi';

export interface Point { x: number; y: number }
export interface Bounds { width: number; height: number; size: number }

const clamp = (value: number, max: number) => Math.min(Math.max(0, max), Math.max(0, value));

export function limit(p: Point, box: Bounds): Point {
  return { x: clamp(p.x, box.width - box.size), y: clamp(p.y, box.height - box.size) };
}

export function dock(p: Point, box: Bounds) {
  const w = box.width - box.size;
  const h = box.height - box.size;
  const distances: [Edge, number][] = [['left', p.x], ['right', w - p.x], ['top', p.y], ['bottom', h - p.y]];
  const [edge] = distances.sort((a, b) => a[1] - b[1])[0];
  const fraction = edge === 'left' || edge === 'right' ? p.y / h : p.x / w;
  return { edge, percent: Math.round(100 * (fraction || 0)) };
}

export function position({ edge, percent }: Pick<Pet, 'edge' | 'percent'>, box: Bounds) {
  const w = box.width - box.size;
  const h = box.height - box.size;
  const t = percent / 100;
  return { x: edge === 'left' ? 0 : edge === 'right' ? w : w * t,
    y: edge === 'top' ? 0 : edge === 'bottom' ? h : h * t };
}

// Prefer an adjacent panel. On a narrow phone use the available viewport.
export function panel(p: Point, box: Bounds) {
  const width = Math.min(388, box.width - 20);
  const height = Math.min(588, box.height - 24);
  const right = p.x + box.size + 8;
  const left = p.x - width - 8;
  if (right + width <= box.width - 8 || left >= 8) {
    return { width, height, left: left >= 8 ? left : right,
      top: 10 + clamp(p.y - height / 2, box.height - height - 20) };
  }
  const above = p.y - height - 8;
  const below = p.y + box.size + 8;
  return { width, height, left: 10 + clamp(p.x - width / 2, box.width - width - 20),
    top: above >= 8 ? above : below + height <= box.height - 8 ? below : box.height - height - 12 };
}
