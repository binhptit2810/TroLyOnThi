const ALLOWED_TAGS = new Set([
  'p',
  'br',
  'div',
  'span',
  'h1',
  'h2',
  'h3',
  'h4',
  'strong',
  'b',
  'em',
  'i',
  'u',
  's',
  'strike',
  'sub',
  'sup',
  'mark',
  'code',
  'pre',
  'blockquote',
  'ul',
  'ol',
  'li',
  'hr',
  'table',
  'thead',
  'tbody',
  'tr',
  'th',
  'td',
  'img',
  'a',
  'font',
  'figure',
  'figcaption',
]);

const STRIP_COMPLETELY_TAGS = new Set([
  'script',
  'style',
  'iframe',
  'object',
  'embed',
  'form',
  'input',
  'button',
  'textarea',
  'select',
  'svg',
  'math',
  'noscript',
  'link',
  'meta',
  'head',
]);

const SAFE_STYLE_PROPS = new Set([
  'font-size',
  'color',
  'background-color',
  'text-align',
  'font-weight',
  'font-style',
  'text-decoration',
]);

function isSafeImageSrc(src: string): boolean {
  const trimmed = src.trim();
  if (!trimmed) return false;
  if (trimmed.startsWith('/api/v1/courses/')) return true;
  if (/^https?:\/\//i.test(trimmed)) return true;
  if (/^data:image\/(png|jpeg|jpg|webp|gif);base64,/i.test(trimmed)) return true;
  return false;
}

function isSafeHref(href: string): boolean {
  return /^https?:\/\//i.test(href.trim());
}

function sanitizeInlineStyle(rawStyle: string): string {
  const parts = rawStyle.split(';');
  const kept: string[] = [];
  for (const part of parts) {
    const colon = part.indexOf(':');
    if (colon <= 0) continue;
    const prop = part.slice(0, colon).trim().toLowerCase();
    const val = part.slice(colon + 1).trim();
    if (!SAFE_STYLE_PROPS.has(prop)) continue;
    if (!val || /url\s*\(|expression\s*\(|javascript:/i.test(val)) continue;
    kept.push(`${prop}: ${val}`);
  }
  return kept.join('; ');
}

function sanitizeNode(node: Node, targetDoc: Document): Node | null {
  if (node.nodeType === Node.TEXT_NODE) {
    return targetDoc.createTextNode(node.textContent ?? '');
  }
  if (node.nodeType !== Node.ELEMENT_NODE) {
    return null;
  }

  const el = node as HTMLElement;
  const tag = el.tagName.toLowerCase();

  if (STRIP_COMPLETELY_TAGS.has(tag)) {
    return null;
  }

  if (!ALLOWED_TAGS.has(tag)) {
    // Giữ lại nội dung con của thẻ layout không nằm trong allowlist (vd: section, article)
    const frag = targetDoc.createDocumentFragment();
    for (const child of Array.from(el.childNodes)) {
      const cleaned = sanitizeNode(child, targetDoc);
      if (cleaned) frag.appendChild(cleaned);
    }
    return frag;
  }

  const out = targetDoc.createElement(tag);

  if (tag === 'img') {
    const src = el.getAttribute('src') ?? el.getAttribute('data-src') ?? '';
    if (!isSafeImageSrc(src)) {
      return null;
    }
    out.setAttribute('src', src.trim());
    const alt = el.getAttribute('alt');
    if (alt) out.setAttribute('alt', alt.slice(0, 200));
    return out;
  }

  if (tag === 'a') {
    const href = el.getAttribute('href') ?? '';
    if (isSafeHref(href)) {
      out.setAttribute('href', href.trim());
      out.setAttribute('target', '_blank');
      out.setAttribute('rel', 'noopener noreferrer');
    }
  }

  if (tag === 'font') {
    const size = el.getAttribute('size');
    const color = el.getAttribute('color');
    if (size && /^[1-7]$/.test(size)) out.setAttribute('size', size);
    if (color && /^[#a-zA-Z0-9(),.\s%-]{1,40}$/.test(color)) out.setAttribute('color', color);
  }

  if (tag === 'td' || tag === 'th') {
    const colspan = el.getAttribute('colspan');
    const rowspan = el.getAttribute('rowspan');
    if (colspan && /^\d+$/.test(colspan)) out.setAttribute('colspan', colspan);
    if (rowspan && /^\d+$/.test(rowspan)) out.setAttribute('rowspan', rowspan);
  }

  const rawStyle = el.getAttribute('style');
  if (rawStyle) {
    const safeStyle = sanitizeInlineStyle(rawStyle);
    if (safeStyle) out.setAttribute('style', safeStyle);
  }

  for (const child of Array.from(el.childNodes)) {
    const cleaned = sanitizeNode(child, targetDoc);
    if (cleaned) out.appendChild(cleaned);
  }

  return out;
}

export function sanitizeLectureHtml(rawHtml: string): string {
  if (!rawHtml || !rawHtml.trim()) return '';
  const parser = new DOMParser();
  const parsed = parser.parseFromString(rawHtml, 'text/html');
  const outDoc = document.implementation.createHTMLDocument('');
  const container = outDoc.createElement('div');

  for (const child of Array.from(parsed.body.childNodes)) {
    const cleaned = sanitizeNode(child, outDoc);
    if (cleaned) container.appendChild(cleaned);
  }
  return container.innerHTML.trim();
}

export function normalizeInitialLectureHtml(rawContent: string): string {
  const trimmed = rawContent.trim();
  if (!trimmed) return '';
  if (/<[a-z][\s\S]*>/i.test(trimmed)) {
    return sanitizeLectureHtml(trimmed);
  }
  // contentEditable có thể trả HTML chỉ gồm text node, không có thẻ bao.
  if (/&(?:amp|lt|gt|nbsp|quot|#\d+|#x[\da-f]+);/i.test(trimmed)) {
    return sanitizeLectureHtml(trimmed.replace(/\r?\n/g, '<br>'));
  }
  // Nội dung thuần từ bản trước -> chuyển thành đoạn <p> sạch để soạn thảo
  const escaped = trimmed
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
  return escaped
    .split(/\n{2,}/)
    .map((block) => `<p>${block.replace(/\n/g, '<br />')}</p>`)
    .join('');
}

export function extractLectureStats(html: string): {
  charCount: number;
  wordCount: number;
  imageCount: number;
  hasContent: boolean;
} {
  if (!html || !html.trim()) {
    return { charCount: 0, wordCount: 0, imageCount: 0, hasContent: false };
  }
  const parser = new DOMParser();
  const doc = parser.parseFromString(html, 'text/html');
  const imageCount = doc.body.querySelectorAll('img').length;
  // Tách khối và dòng nhưng giữ liền các từ được định dạng bằng thẻ inline.
  for (const el of doc.body.querySelectorAll(
    'p, div, h1, h2, h3, h4, br, hr, li, ul, ol, blockquote, pre, td, th, figure, figcaption',
  )) {
    el.before(' ');
    el.after(' ');
  }
  const text = (doc.body.textContent ?? '').replace(/\s+/g, ' ').trim();
  const charCount = text.length;
  const wordCount = text ? text.split(' ').length : 0;
  return {
    charCount,
    wordCount,
    imageCount,
    hasContent: charCount > 0 || imageCount > 0,
  };
}

export function dataUrlToImageFile(dataUrl: string, index: number): File | null {
  const match = /^data:(image\/(?:png|jpeg|jpg|webp|gif));base64,(.+)$/i.exec(dataUrl.trim());
  if (!match) return null;
  const mime = match[1].toLowerCase() === 'image/jpg' ? 'image/jpeg' : match[1].toLowerCase();
  const ext =
    mime === 'image/png'
      ? 'png'
      : mime === 'image/jpeg'
        ? 'jpg'
        : mime === 'image/webp'
          ? 'webp'
          : 'gif';
  try {
    const binary = atob(match[2]);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    return new File([bytes], `pasted-image-${index}.${ext}`, { type: mime });
  } catch {
    return null;
  }
}
