// A line-for-line port of app/src/main/java/com/lunapad/doc/{Doc,MarkdownCodec}.kt, so the web and the app
// read and write exactly the same Markdown. shared/codec-cases.json is checked by both sides' tests.
//
// Model:
//   RichText = { text, paras: [{ kind, checked }], runs: [{ start, end, style, url }] }
//   Doc      = { blocks: [ { type: 'text', rt } | { type: 'table', rows: RichText[][] } ] }

export const STYLES = ['Bold', 'Italic', 'Underline', 'Strike', 'Code', 'Link'];
export const KINDS = ['Body', 'H1', 'H2', 'H3', 'Bullet', 'Numbered', 'Check', 'Quote'];
export const UNCHECKED = '☐';
export const CHECKED = '☑';

const ESCAPABLE = '\\`*_~<>[]()#+-.!|' + UNCHECKED + CHECKED;
const NUMBERED = /^(\d{1,9})\. /;
const TASK = /^[-*] \[([ xX])] /;
const TABLE_SEPARATOR = /^\s*\|?\s*:?-+:?\s*(\|\s*:?-+:?\s*)*\|?\s*$/;

export const para = (kind = 'Body', checked = false) => ({ kind, checked });
export const richText = (text = '', paras = [para()], runs = []) => ({ text, paras, runs });
export const isList = (k) => k === 'Bullet' || k === 'Numbered' || k === 'Check' || k === 'Quote';
export const isHeading = (k) => k === 'H1' || k === 'H2' || k === 'H3';

// ---------- RichText helpers ----------

export function lineStarts(text) {
  const out = [0];
  for (let i = 0; i < text.length; i++) if (text[i] === '\n') out.push(i + 1);
  return out;
}

export function lineCount(rt) { return lineStarts(rt.text).length; }
export function lineStart(rt, line) { return lineStarts(rt.text)[line]; }
export function lineEnd(rt, line) {
  const s = lineStarts(rt.text);
  return line + 1 < s.length ? s[line + 1] - 1 : rt.text.length;
}

/** Sorts, clips, merges and splits runs so they are canonical: no overlaps per style, none across '\n'. */
export function normalize(runs, text) {
  const out = [];
  const groups = new Map();
  for (const r0 of runs) {
    const r = { ...r0, start: clamp(r0.start, 0, text.length), end: clamp(r0.end, 0, text.length) };
    if (r.start >= r.end) continue;
    const key = r.style + '\u0000' + (r.url ?? '\u0001');
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(r);
  }
  for (const group of groups.values()) {
    let cur = null;
    for (const r of [...group].sort((a, b) => a.start - b.start)) {
      if (cur && r.start <= cur.end) cur = { ...cur, end: Math.max(cur.end, r.end) };
      else { if (cur) out.push(cur); cur = r; }
    }
    if (cur) out.push(cur);
  }
  const split = [];
  for (const r of out) {
    let a = r.start;
    while (a < r.end) {
      let nl = text.indexOf('\n', a);
      if (nl < 0 || nl >= r.end) nl = r.end;
      if (nl > a) split.push({ ...r, start: a, end: nl });
      a = nl + 1;
    }
  }
  return split.sort((a, b) => a.start - b.start || STYLES.indexOf(a.style) - STYLES.indexOf(b.style));
}

const clamp = (v, lo, hi) => Math.min(Math.max(v, lo), hi);

export function numberOf(rt, line) {
  let n = 1;
  for (let i = line - 1; i >= 0 && rt.paras[i].kind === 'Numbered'; i--) n++;
  return n;
}

// ---------- Reading ----------

export function parse(md) {
  const lines = md.replace(/\r\n/g, '\n').split('\n');
  const blocks = [];
  let text = [];
  let i = 0;
  while (i < lines.length) {
    if (isTableStart(lines, i)) {
      blocks.push({ type: 'text', rt: textBlock(text) }); text = [];
      const rows = [splitRow(lines[i]).map(cell)];
      i += 2;
      while (i < lines.length && lines[i].trimStart().startsWith('|')) { rows.push(splitRow(lines[i]).map(cell)); i++; }
      const cols = rows[0].length;
      blocks.push({ type: 'table', rows: rows.map((r) => Array.from({ length: cols }, (_, c) => r[c] ?? richText())) });
    } else { text.push(lines[i]); i++; }
  }
  blocks.push({ type: 'text', rt: textBlock(text) });
  return { blocks };
}

function isTableStart(lines, i) {
  return i + 1 < lines.length && lines[i].trimStart().startsWith('|') && lines[i + 1].includes('|') && TABLE_SEPARATOR.test(lines[i + 1]);
}

function cell(md) { const [t, r] = parseInline(md.trim()); return richText(t, [para()], r); }

function splitRow(line) {
  const cells = []; let cur = '';
  const s = line.trim();
  let i = 0;
  while (i < s.length) {
    const ch = s[i];
    if (ch === '\\' && i + 1 < s.length) { cur += ch + s[i + 1]; i += 2; continue; }
    if (ch === '|') { cells.push(cur); cur = ''; } else cur += ch;
    i++;
  }
  cells.push(cur);
  if (s.startsWith('|')) cells.shift();
  if (s.endsWith('|') && !s.endsWith('\\|') && cells.length) cells.pop();
  return cells.length ? cells : [''];
}

function textBlock(lines) {
  if (!lines.length) return richText();
  let text = ''; const paras = []; const runs = [];
  lines.forEach((line, i) => {
    if (i > 0) text += '\n';
    const [p, t, r] = parseLine(line);
    const off = text.length;
    text += t; paras.push(p);
    for (const x of r) runs.push({ ...x, start: x.start + off, end: x.end + off });
  });
  return richText(text, paras, normalize(runs, text));
}

/** One saved line: its paragraph kind and its visible text with formatting. */
export function parseLine(line) {
  let hashes = 0;
  while (hashes < line.length && line[hashes] === '#') hashes++;
  let p, rest;
  if (hashes >= 1 && hashes <= 3 && line[hashes] === ' ') { p = para(KINDS[hashes]); rest = line.slice(hashes + 1); }
  else if (line.startsWith(UNCHECKED + ' ')) { p = para('Check'); rest = line.slice(2); }
  else if (line.startsWith(CHECKED + ' ')) { p = para('Check', true); rest = line.slice(2); }
  else if (TASK.test(line)) { p = para('Check', line[3] !== ' '); rest = line.slice(6); }
  else if (line.startsWith('- ') || line.startsWith('* ') || line.startsWith('+ ')) { p = para('Bullet'); rest = line.slice(2); }
  else if (line.startsWith('> ')) { p = para('Quote'); rest = line.slice(2); }
  else if (line === '>') { p = para('Quote'); rest = ''; }
  else if (NUMBERED.test(line)) { p = para('Numbered'); rest = line.slice(line.match(NUMBERED)[0].length); }
  else { p = para(); rest = line; }
  const [t, r] = parseInline(rest);
  return [p, t, r];
}

/** A saved line as plain text, without Markdown (for the note list). */
export function plainLine(line) {
  if (line.trimStart().startsWith('|')) {
    if (TABLE_SEPARATOR.test(line)) return '';
    return splitRow(line).map((c) => parseInline(c.trim())[0]).join('  ').trim();
  }
  return parseLine(line)[1];
}

const isWord = (c) => c !== undefined && /[\p{L}\p{N}]/u.test(c);

function find(s, d, from, accept = () => true) {
  let i = from;
  while (i <= s.length - d.length) {
    if (s[i] === '\\' && i + 1 < s.length && ESCAPABLE.includes(s[i + 1])) { i += 2; continue; }
    if (s.startsWith(d, i) && accept(i)) return i;
    i++;
  }
  return -1;
}

function unescape(s) {
  let out = ''; let i = 0;
  while (i < s.length) {
    if (s[i] === '\\' && i + 1 < s.length && ESCAPABLE.includes(s[i + 1])) { out += s[i + 1]; i += 2; } else { out += s[i]; i++; }
  }
  return out;
}

export function parseInline(s) {
  let out = ''; const runs = [];
  const open = new Map();
  const styleOf = (d) => (d === '**' ? 'Bold' : d === '~~' ? 'Strike' : d === '<u>' ? 'Underline' : 'Italic');
  const close = (d) => { const st = open.get(d); open.delete(d); if (out.length > st) runs.push({ start: st, end: out.length, style: styleOf(d) }); };
  let i = 0;
  while (i < s.length) {
    const ch = s[i];
    if (ch === '\\' && i + 1 < s.length && ESCAPABLE.includes(s[i + 1])) { out += s[i + 1]; i += 2; }
    else if (ch === '`') {
      const j = find(s, '`', i + 1);
      if (j < 0) { out += ch; i++; } else {
        const st = out.length;
        out += unescape(s.slice(i + 1, j));
        if (out.length > st) runs.push({ start: st, end: out.length, style: 'Code' });
        i = j + 1;
      }
    } else if (s.startsWith('**', i) || s.startsWith('~~', i)) {
      const d = s.slice(i, i + 2);
      if (open.has(d)) close(d);
      else if (find(s, d, i + 2) >= 0) open.set(d, out.length);
      else out += d;
      i += 2;
    } else if (s.startsWith('<u>', i) && !open.has('<u>') && find(s, '</u>', i + 3) >= 0) { open.set('<u>', out.length); i += 3; }
    else if (s.startsWith('</u>', i) && open.has('<u>')) { close('<u>'); i += 4; }
    else if (ch === '*') {
      if (open.has('*')) close('*');
      else if (find(s, '*', i + 1) >= 0) open.set('*', out.length);
      else out += ch;
      i++;
    } else if (ch === '_') {
      // Underscores only count at word edges, so snake_case_names stay as typed.
      if (open.has('_') && !isWord(s[i + 1])) close('_');
      else if (!open.has('_') && !isWord(s[i - 1]) && find(s, '_', i + 1, (k) => !isWord(s[k + 1])) >= 0) open.set('_', out.length);
      else out += ch;
      i++;
    } else if (ch === '[') {
      const mid = find(s, '](', i + 1);
      const end = mid >= 0 ? find(s, ')', mid + 2) : -1;
      if (end < 0) { out += ch; i++; } else {
        const [inner, innerRuns] = parseInline(s.slice(i + 1, mid));
        const st = out.length;
        out += inner;
        for (const r of innerRuns) runs.push({ ...r, start: r.start + st, end: r.end + st });
        if (inner.length) runs.push({ start: st, end: out.length, style: 'Link', url: unescape(s.slice(mid + 2, end)) });
        i = end + 1;
      }
    } else { out += ch; i++; }
  }
  for (const d of [...open.keys()]) close(d);
  return [out, normalize(runs, out)];
}

// ---------- Writing ----------

export function serialize(doc) {
  return doc.blocks.map((b) => {
    if (b.type === 'text') {
      const n = lineCount(b.rt);
      const out = [];
      for (let i = 0; i < n; i++) out.push(line(b.rt, i));
      return out.join('\n');
    }
    let s = '';
    b.rows.forEach((cells, r) => {
      if (r > 0) s += '\n';
      s += '| ' + cells.map((c) => inline(c.text, c.runs, true)).join(' | ') + ' |';
      if (r === 0) s += '\n|' + ' --- |'.repeat(cells.length);
    });
    return s;
  }).join('\n');
}

function line(rt, i) {
  const a = lineStart(rt, i); const b = lineEnd(rt, i);
  const runs = rt.runs.filter((r) => r.start >= a && r.end <= b).map((r) => ({ ...r, start: r.start - a, end: r.end - a }));
  const md = inline(rt.text.slice(a, b), runs, false);
  const p = rt.paras[i];
  switch (p.kind) {
    case 'H1': return '# ' + md;
    case 'H2': return '## ' + md;
    case 'H3': return '### ' + md;
    case 'Bullet': return '- ' + md;
    case 'Numbered': return numberOf(rt, i) + '. ' + md;
    case 'Check': return (p.checked ? CHECKED : UNCHECKED) + ' ' + md;
    case 'Quote': return '> ' + md;
    default: return escapeLineStart(md);
  }
}

/** A normal line that happens to start like a list, heading or table gets a backslash so it stays normal. */
function escapeLineStart(md) {
  if (!md.length) return md;
  const m = md.match(NUMBERED);
  if (m) return m[1] + '\\' + md.slice(m[1].length);
  return parseLine(md)[0].kind !== 'Body' || md[0] === '|' || md[0] === '>' || md[0] === '+' ? '\\' + md : md;
}

const ORDER = ['Link', 'Bold', 'Italic', 'Underline', 'Strike', 'Code'];
const opener = (r) => ({ Link: '[', Bold: '**', Italic: '*', Underline: '<u>', Strike: '~~', Code: '`' })[r.style];
const closer = (r) => (r.style === 'Link'
  ? '](' + (r.url ?? '').replaceAll('\\', '\\\\').replaceAll(')', '\\)').replaceAll(' ', '%20') + ')'
  : { Bold: '**', Italic: '*', Underline: '</u>', Strike: '~~', Code: '`' }[r.style]);

export function inline(text, runs, cell) {
  let sb = '';
  const stack = [];
  const key = (r) => r.style + '\u0000' + (r.url ?? '\u0001');
  for (let i = 0; i <= text.length; i++) {
    const want = i < text.length
      ? runs.filter((r) => i >= r.start && i < r.end).sort((a, b) => ORDER.indexOf(a.style) - ORDER.indexOf(b.style))
      : [];
    const wantKeys = want.map(key);
    const opening = want.filter((w) => !stack.some((s) => key(s) === key(w)));
    let k = stack.findIndex((s) => !wantKeys.includes(key(s)));
    // Nothing can open inside code (it would be read literally), so close the code span first.
    const codeAt = stack.findIndex((s) => s.style === 'Code');
    if (codeAt >= 0 && opening.some((o) => o.style !== 'Code')) k = k < 0 ? codeAt : Math.min(k, codeAt);
    if (k >= 0) { for (let j = stack.length - 1; j >= k; j--) sb += closer(stack[j]); stack.length = k; }
    for (const w of want) if (!stack.some((s) => key(s) === key(w))) { sb += opener(w); stack.push(w); }
    if (i === text.length) break;
    const ch = text[i];
    const inCode = stack.some((s) => s.style === 'Code');
    if (inCode && (ch === '`' || ch === '\\')) sb += '\\' + ch;
    else if (cell && ch === '|') sb += '\\|';
    else if (!inCode && '\\*_~`[]<'.includes(ch)) sb += '\\' + ch;
    else sb += ch;
  }
  return sb;
}

// ---------- Note list helpers (match Note.kt) ----------

export function titleOf(body) {
  return plainLine(body.split('\n')[0]).trim() || 'New note';
}

export function previewOf(body) {
  return body.split('\n').slice(1).map((l) => plainLine(l).trim()).filter((l) => l.trim()).slice(0, 2).join('  ');
}

// ---------- Fixture form (shared with the Kotlin tests) ----------

const rtJson = (rt) => ({
  text: rt.text,
  paras: rt.paras.map((p) => p.kind + (p.checked ? '+' : '')),
  runs: rt.runs.map((r) => [r.start, r.end, r.style, r.url ?? null]),
});

export function docJson(doc) {
  return doc.blocks.map((b) => (b.type === 'text' ? rtJson(b.rt) : { rows: b.rows.map((r) => r.map(rtJson)) }));
}
