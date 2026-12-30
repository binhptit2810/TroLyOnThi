// Some models still emit Markdown and TeX in plain-text mode. Render a small
// subset as React text, never HTML. Leave unsupported formulas intact.
const symbols: Record<string, string> = {
  cdot: '·', times: '×', div: '÷', pm: '±', leq: '≤', geq: '≥', neq: '≠',
  rightarrow: '→', Rightarrow: '⇒', Longrightarrow: '⇒', pi: 'π', infty: '∞',
};

function formula(source: string) {
  const value = source.slice(2, -2).trim()
    .replace(/\\frac\{([^{}]+)\}\{([^{}]+)\}/g, '(($1)/($2))')
    .replace(/\\sqrt\{([^{}]+)\}/g, '√($1)')
    .replace(/\\[;,!]/g, ' ')
    .replace(/\\([a-zA-Z]+)/g, (token, name: string) => Object.hasOwn(symbols, name) ? symbols[name] : token);
  return value.includes('\\') ? source : value;
}

const parts = /(`{3}[\s\S]*?`{3}|`[^`\n]+`|\\\([\s\S]*?\\\)|\\\[[\s\S]*?\\\]|(?<![\p{L}\p{N}_])\*\*[^*\n]+\*\*|^#{1,4} [^\n]+)/gmu;

export function TutorAnswer({ text }: { text: string }) {
  return text.split(parts).map((part, index) => {
    if (index % 2 === 0) return part;
    if (part.startsWith('```')) {
      const code = part.slice(3, -3).replace(/^[\w#+.-]*\r?\n/, '').trimEnd();
      return <code className="pet-code" key={index}>{code}</code>;
    }
    if (part.startsWith('`')) return <code key={index}>{part.slice(1, -1)}</code>;
    if (part.startsWith('\\')) return formula(part);
    if (part.startsWith('#')) return <strong key={index}>{part.replace(/^#+ /, '')}</strong>;
    return <strong key={index}>{part.slice(2, -2)}</strong>;
  });
}
