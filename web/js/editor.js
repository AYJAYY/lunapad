// The rich-text editor for the web: a contenteditable page that shows formatting, never Markdown.
//
// The DOM is read into a flat list of items, the same shape the app's editor works on:
//   { type: 'para', kind, checked, text, runs }   one per line
//   { type: 'table', rows: [[{ text, runs }]] }   single-line cells, first row is the header
// Typing inside one line is left to the browser. Everything structural (Enter, joining lines, deleting
// across lines, paste, paragraph kinds, code, links, tables, undo) is done on the items and re-rendered,
// so the browser never invents markup we can't save.

import * as C from './codec.js';

const TAG_STYLE = { B: 'Bold', STRONG: 'Bold', I: 'Italic', EM: 'Italic', U: 'Underline', S: 'Strike', STRIKE: 'Strike', DEL: 'Strike', CODE: 'Code' };
const BLOCK = new Set(['DIV', 'P', 'H1', 'H2', 'H3', 'H4', 'H5', 'H6', 'LI', 'UL', 'OL', 'BLOCKQUOTE', 'PRE', 'SECTION', 'ARTICLE']);
const ORDER = ['Link', 'Bold', 'Italic', 'Underline', 'Strike', 'Code'];
const OPEN = { Bold: 'b', Italic: 'i', Underline: 'u', Strike: 's', Code: 'code' };

const esc = (s) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
const line = (text = '', runs = []) => ({ text, runs });
const paraItem = (kind = 'Body', checked = false, text = '', runs = []) => ({ type: 'para', kind, checked, text, runs });

// ---------------------------------------------------------------- Markdown <-> items

export function itemsFromMarkdown(md) {
  const items = [];
  for (const b of C.parse(md).blocks) {
    if (b.type === 'table') { items.push({ type: 'table', rows: b.rows.map((r) => r.map((c) => line(c.text, c.runs))) }); continue; }
    const starts = C.lineStarts(b.rt.text);
    starts.forEach((a, i) => {
      const e = i + 1 < starts.length ? starts[i + 1] - 1 : b.rt.text.length;
      const runs = b.rt.runs.filter((r) => r.start >= a && r.end <= e).map((r) => ({ ...r, start: r.start - a, end: r.end - a }));
      const p = b.rt.paras[i];
      items.push(paraItem(p.kind, p.checked, b.rt.text.slice(a, e), runs));
    });
  }
  return normalizeItems(items);
}

/** Paragraphs around and between tables, as the document model requires. */
function normalizeItems(items) {
  const out = [];
  for (const it of items) {
    if (it.type === 'table' && (!out.length || out[out.length - 1].type === 'table')) out.push(paraItem());
    out.push(it);
  }
  if (!out.length || out[out.length - 1].type === 'table') out.push(paraItem());
  return out;
}

export function markdownFromItems(items) {
  const blocks = [];
  let paras = [];
  const flush = () => {
    if (!paras.length) return;
    let text = ''; const runs = [];
    paras.forEach((p, i) => {
      if (i) text += '\n';
      for (const r of p.runs) runs.push({ ...r, start: r.start + text.length, end: r.end + text.length });
      text += p.text;
    });
    blocks.push({ type: 'text', rt: C.richText(text, paras.map((p) => C.para(p.kind, p.checked)), C.normalize(runs, text)) });
    paras = [];
  };
  for (const it of normalizeItems(items)) {
    if (it.type === 'para') paras.push(it);
    else { flush(); blocks.push({ type: 'table', rows: it.rows.map((r) => r.map((c) => C.richText(c.text, [C.para()], C.normalize(c.runs, c.text)))) }); }
  }
  flush();
  return C.serialize({ blocks });
}

// ---------------------------------------------------------------- lines and global offsets

/** Every editable line in order: paragraphs, and table cells row by row. Offsets count '\n' between lines. */
function linesOf(items) {
  const out = []; let g = 0;
  for (const item of items) {
    if (item.type === 'para') { out.push({ item, r: -1, c: -1, ln: item, start: g }); g += item.text.length + 1; }
    else item.rows.forEach((row, r) => row.forEach((cell, c) => { out.push({ item, r, c, ln: cell, start: g }); g += cell.text.length + 1; }));
  }
  return out;
}

function globalOf(items, ref) {
  if (!ref) return null;
  const l = linesOf(items).find((x) => x.item === ref.item && x.r === ref.r && x.c === ref.c);
  return l ? l.start + Math.min(ref.off, l.ln.text.length) : null;
}

function lineAt(items, g) {
  const ls = linesOf(items);
  for (const l of ls) if (g <= l.start + l.ln.text.length) return { ...l, off: Math.max(0, g - l.start) };
  const l = ls[ls.length - 1];
  return { ...l, off: l.ln.text.length };
}

// ---------------------------------------------------------------- reading the DOM

function stylesOf(el, inherited) {
  let s = inherited;
  const add = (style, url) => { if (!s.some((x) => x.style === style)) s = [...s, { style, url }]; };
  if (TAG_STYLE[el.tagName]) add(TAG_STYLE[el.tagName]);
  if (el.tagName === 'A' && el.getAttribute('href') != null) add('Link', el.getAttribute('href'));
  if (el.tagName === 'SPAN' || el.tagName === 'FONT') {
    const st = el.style;
    if (st.fontWeight === 'bold' || Number(st.fontWeight) >= 600) add('Bold');
    if (st.fontStyle === 'italic') add('Italic');
    const td = `${st.textDecorationLine || ''} ${st.textDecoration || ''}`;
    if (td.includes('underline')) add('Underline');
    if (td.includes('line-through')) add('Strike');
  }
  return s;
}

/**
 * Reads the page into items. `points` are DOM positions ({node, offset}) to find; each comes back as a
 * reference to a line, so it survives normalisation.
 */
function readDom(root, points = []) {
  const items = [];
  const refs = points.map(() => null);
  const hit = (node, k, ref) => points.forEach((p, i) => { if (refs[i] == null && p.node === node && p.offset === k) refs[i] = ref(); });

  /** Walks inline content into `cur` lines; `split` starts a new line (paragraphs) or a space (cells). */
  function walk(node, styles, ctx) {
    const n = node.childNodes.length;
    for (let k = 0; k <= n; k++) {
      hit(node, k, () => ctx.ref(ctx.cur().text.length));
      if (k === n) break;
      const ch = node.childNodes[k];
      if (ch.nodeType === 3) {
        const t = ch.data.replace(/[\n\r ]/g, (m) => (m === ' ' ? ' ' : ' '));
        points.forEach((p, i) => { if (refs[i] == null && p.node === ch) refs[i] = ctx.ref(ctx.cur().text.length + Math.min(p.offset, t.length)); });
        ctx.add(t, styles);
      } else if (ch.nodeType === 1) {
        if (ch.tagName === 'BR') ctx.br();
        else if (BLOCK.has(ch.tagName)) { ctx.blockBreak(); walk(ch, styles, ctx); ctx.blockBreak(); }
        else walk(ch, stylesOf(ch, styles), ctx);
      }
    }
  }

  function addTo(ln, t, styles) {
    for (const s of styles) ln.runs.push({ start: ln.text.length, end: ln.text.length + t.length, style: s.style, ...(s.style === 'Link' ? { url: s.url } : {}) });
    ln.text += t;
  }

  /** A paragraph element: one or more para items. */
  function readPara(el, kind, checked) {
    const made = [paraItem(kind, checked)];
    let byBr = false;
    const ctx = {
      cur: () => made[made.length - 1],
      ref: (off) => ({ item: made[made.length - 1], r: -1, c: -1, off }),
      add: (t, st) => { addTo(made[made.length - 1], t, st); byBr = false; },
      br: () => { made.push(paraItem(kind)); byBr = true; },
      blockBreak: () => { if (made[made.length - 1].text !== '') { made.push(paraItem(kind)); byBr = false; } },
    };
    walk(el, [], ctx);
    // A trailing <br> only holds an empty line open; it isn't a line of its own.
    if (made.length > 1 && byBr && made[made.length - 1].text === '') made.pop();
    if (made.length > 1 && made[made.length - 1].text === '' && !byBr) made.pop();
    return made;
  }

  function readTable(el) {
    const item = { type: 'table', rows: [] };
    for (const tr of el.querySelectorAll(':scope > tbody > tr, :scope > tr, :scope > thead > tr')) {
      const r = item.rows.length; const row = [];
      for (const td of tr.children) {
        if (td.tagName !== 'TD' && td.tagName !== 'TH') continue;
        const c = row.length; const ln = line();
        const ctx = {
          cur: () => ln, ref: (off) => ({ item, r, c, off }),
          add: (t, st) => addTo(ln, t, st), br: () => addTo(ln, ' ', []), blockBreak: () => {},
        };
        walk(td, [], ctx);
        ln.text = ln.text.replace(/ +$/, (m) => (ln.text.trim() ? m : ''));
        row.push(ln);
      }
      if (row.length) item.rows.push(row);
    }
    const cols = Math.max(1, ...item.rows.map((r) => r.length));
    if (!item.rows.length) return null;
    item.rows = item.rows.map((r) => Array.from({ length: cols }, (_, c) => r[c] ?? line()));
    return item;
  }

  // Inline content sitting directly in the page becomes a paragraph. It is read in place (a stand-in
  // parent over the real nodes), so selection points inside it still match.
  let loose = null;
  const kids = [...root.childNodes];
  for (let k = 0; k <= kids.length; k++) {
    const before = items.length;
    const ch = kids[k];
    const isLoose = ch && (ch.nodeType === 3 || (ch.nodeType === 1 && !BLOCK.has(ch.tagName) && ch.tagName !== 'TABLE'));
    if (!isLoose && loose) { items.push(...readPara({ childNodes: loose }, 'Body', false)); loose = null; }
    if (k === kids.length) { hit(root, k, () => { const last = items[items.length - 1]; return last?.type === 'para' ? { item: last, r: -1, c: -1, off: last.text.length } : null; }); break; }
    if (isLoose) {
      if (ch.nodeType === 3 && !ch.data.trim() && !loose) continue; // whitespace between blocks
      (loose ??= []).push(ch);
      continue;
    }
    if (ch.nodeType !== 1) continue;
    if (ch.tagName === 'TABLE') { const t = readTable(ch); if (t) items.push(t); }
    else items.push(...readPara(ch, C.KINDS.includes(ch.dataset.kind) ? ch.dataset.kind : 'Body', ch.dataset.kind === 'Check' && ch.hasAttribute('data-checked')));
    const first = items[before];
    if (first) hit(root, k, () => ({ item: first, r: first.type === 'table' ? 0 : -1, c: first.type === 'table' ? 0 : -1, off: 0 }));
  }
  return { items: normalizeItems(items), refs };
}

// ---------------------------------------------------------------- rendering

function inlineHtml(text, runs) {
  if (!text) return '<br>';
  const cuts = new Set([0, text.length]);
  for (const r of runs) { cuts.add(Math.max(0, Math.min(text.length, r.start))); cuts.add(Math.max(0, Math.min(text.length, r.end))); }
  const xs = [...cuts].sort((a, b) => a - b);
  let html = '';
  for (let i = 0; i + 1 < xs.length; i++) {
    const a = xs[i]; const b = xs[i + 1];
    const on = runs.filter((r) => r.start <= a && r.end >= b).sort((p, q) => ORDER.indexOf(p.style) - ORDER.indexOf(q.style));
    let open = ''; let close = '';
    for (const r of on) {
      if (r.style === 'Link') { open += `<a href="${esc(r.url ?? '')}" target="_blank" rel="noopener noreferrer">`; close = '</a>' + close; }
      else { open += `<${OPEN[r.style]}>`; close = `</${OPEN[r.style]}>` + close; }
    }
    html += open + esc(text.slice(a, b)) + close;
  }
  return html;
}

function renderItems(items) {
  return items.map((it) => {
    if (it.type === 'para') {
      const checked = it.kind === 'Check' && it.checked ? ' data-checked' : '';
      return `<div class="para" data-kind="${it.kind}"${checked}>${inlineHtml(it.text, it.runs)}</div>`;
    }
    return `<table><tbody>${it.rows.map((row) => `<tr>${row.map((c) => `<td>${inlineHtml(c.text, c.runs)}</td>`).join('')}</tr>`).join('')}</tbody></table>`;
  }).join('');
}

// ---------------------------------------------------------------- edits on items

function cutRuns(runs, a, b) {
  // Remove [a, b) from a line's runs, shifting what follows.
  const d = b - a; const out = [];
  for (const r of runs) {
    let s = r.start; let e = r.end;
    if (e <= a) { out.push(r); continue; }
    if (s >= b) { out.push({ ...r, start: s - d, end: e - d }); continue; }
    s = s < a ? s : a; e = e > b ? e - d : a;
    if (e > s) out.push({ ...r, start: s, end: e });
  }
  return out;
}

function deleteRange(items, a, b) {
  if (a >= b) return items;
  const A = lineAt(items, a); const B = lineAt(items, b);
  if (A.ln === B.ln) {
    A.ln.runs = cutRuns(A.ln.runs, A.off, B.off);
    A.ln.text = A.ln.text.slice(0, A.off) + A.ln.text.slice(B.off);
    return items;
  }
  if (A.r < 0 && B.r < 0) {
    // Paragraph to paragraph: join them, dropping everything in between (tables included).
    const ia = items.indexOf(A.item); const ib = items.indexOf(B.item);
    const tailRuns = cutRuns(B.ln.runs, 0, B.off).map((r) => ({ ...r, start: r.start + A.off, end: r.end + A.off }));
    A.ln.runs = [...cutRuns(A.ln.runs, A.off, A.ln.text.length), ...tailRuns];
    A.ln.text = A.ln.text.slice(0, A.off) + B.ln.text.slice(B.off);
    items.splice(ia + 1, ib - ia);
    return items;
  }
  // The range touches a table: clear text line by line, keep structure.
  for (const l of linesOf(items)) {
    const s = Math.max(a, l.start) - l.start; const e = Math.min(b, l.start + l.ln.text.length) - l.start;
    if (e > s) { l.ln.runs = cutRuns(l.ln.runs, s, e); l.ln.text = l.ln.text.slice(0, s) + l.ln.text.slice(e); }
  }
  return items;
}

function insertText(items, g, text) {
  const L = lineAt(items, g);
  const lines = L.r >= 0 ? [text.replace(/\s*\n\s*/g, ' ')] : text.split('\n');
  const head = L.ln.text.slice(0, L.off); const tail = L.ln.text.slice(L.off);
  const tailRuns = cutRuns(L.ln.runs, 0, L.off);
  L.ln.runs = cutRuns(L.ln.runs, L.off, L.ln.text.length);
  if (lines.length === 1) {
    L.ln.text = head + lines[0] + tail;
    L.ln.runs = [...L.ln.runs, ...tailRuns.map((r) => ({ ...r, start: r.start + head.length + lines[0].length, end: r.end + head.length + lines[0].length }))];
    return { items, caret: g + lines[0].length };
  }
  L.ln.text = head + lines[0];
  const fresh = lines.slice(1).map((t) => paraItem('Body', false, t));
  const last = fresh[fresh.length - 1];
  last.runs = tailRuns.map((r) => ({ ...r, start: r.start + last.text.length, end: r.end + last.text.length }));
  last.text += tail;
  items.splice(items.indexOf(L.item) + 1, 0, ...fresh);
  return { items, caret: g + text.length };
}

function splitAt(items, g) {
  const L = lineAt(items, g);
  if (L.r >= 0) return null;
  const p = L.item;
  const next = paraItem(C.isHeading(p.kind) ? 'Body' : p.kind, false, p.text.slice(L.off), cutRuns(p.runs, 0, L.off));
  p.runs = cutRuns(p.runs, L.off, p.text.length);
  p.text = p.text.slice(0, L.off);
  items.splice(items.indexOf(p) + 1, 0, next);
  return g + 1;
}

/** Adds [style] over [a, b), or takes it away if it's already on all of it. */
function toggleStyle(items, a, b, style, url) {
  const parts = [];
  for (const l of linesOf(items)) {
    const s = Math.max(a, l.start) - l.start; const e = Math.min(b, l.start + l.ln.text.length) - l.start;
    if (e > s) parts.push({ ln: l.ln, s, e });
  }
  const covered = (ln, s, e) => {
    for (let i = s; i < e; i++) if (!ln.runs.some((r) => r.style === style && r.start <= i && r.end > i)) return false;
    return true;
  };
  const remove = style !== 'Link' && parts.every((p) => covered(p.ln, p.s, p.e));
  for (const p of parts) {
    // Take the style off the range first (links: any link), then add it back if wanted.
    const keep = [];
    for (const r of p.ln.runs) {
      if (r.style !== style || r.end <= p.s || r.start >= p.e) { keep.push(r); continue; }
      if (r.start < p.s) keep.push({ ...r, end: p.s });
      if (r.end > p.e) keep.push({ ...r, start: p.e });
    }
    if (!remove && !(style === 'Link' && !url)) keep.push({ start: p.s, end: p.e, style, ...(style === 'Link' ? { url } : {}) });
    p.ln.runs = C.normalize(keep, p.ln.text);
  }
}

function parasIn(items, a, b) {
  return linesOf(items).filter((l) => l.r < 0 && l.start <= b && l.start + l.ln.text.length >= a).map((l) => l.item);
}

// ---------------------------------------------------------------- the editor

export class Editor extends EventTarget {
  constructor(page) {
    super();
    this.page = page;
    this.undo = []; this.redo = [];
    this.lastInput = 0;
    this.saved = '';
    page.contentEditable = 'true';
    page.spellcheck = true;
    document.execCommand('defaultParagraphSeparator', false, 'div');
    document.execCommand('styleWithCSS', false, false);

    page.addEventListener('keydown', (e) => this.#keydown(e));
    page.addEventListener('beforeinput', (e) => this.#beforeinput(e));
    page.addEventListener('input', (e) => this.#input(e));
    page.addEventListener('paste', (e) => this.#paste(e));
    page.addEventListener('click', (e) => this.#click(e));
    page.addEventListener('drop', (e) => e.preventDefault());
    document.addEventListener('selectionchange', () => { if (this.hasFocus()) this.dispatchEvent(new Event('selection')); });
  }

  hasFocus() { const s = getSelection(); return !!s.rangeCount && this.page.contains(s.anchorNode); }

  /** Shows a note. Resets undo. */
  load(md, { focusEnd = false } = {}) {
    this.items = itemsFromMarkdown(md);
    this.saved = md;
    this.undo = []; this.redo = [];
    this.#render(focusEnd ? Infinity : null);
    this.page.scrollTop = 0;
  }

  /** Replaces the text after a change elsewhere, keeping the caret about where it was. */
  replace(md) {
    const sel = this.#selection();
    this.items = itemsFromMarkdown(md);
    this.saved = md;
    this.#render(sel ? sel.a : null);
  }

  markdown() { return markdownFromItems(this.#read().items); }

  /** True when the page differs from what was last loaded or saved. */
  get dirty() { return this.markdown() !== this.saved; }
  markSaved(md) { this.saved = md; }

  // ---------- selection as global offsets

  #read(points = []) { const r = readDom(this.page, points); this.items = r.items; return r; }

  #selection() {
    const s = getSelection();
    if (!s.rangeCount || !this.page.contains(s.anchorNode)) return null;
    const rg = s.getRangeAt(0);
    const { items, refs } = this.#read([{ node: rg.startContainer, offset: rg.startOffset }, { node: rg.endContainer, offset: rg.endOffset }]);
    const a = globalOf(items, refs[0]); const b = globalOf(items, refs[1]);
    if (a == null || b == null) return null;
    return { a: Math.min(a, b), b: Math.max(a, b), collapsed: a === b };
  }

  #domPoint(g) {
    const fields = [];
    for (const el of this.page.children) {
      if (el.tagName === 'TABLE') el.querySelectorAll('td').forEach((td) => fields.push(td));
      else fields.push(el);
    }
    const ls = linesOf(this.items);
    let idx = ls.findIndex((l) => g <= l.start + l.ln.text.length);
    if (idx < 0) idx = ls.length - 1;
    const el = fields[idx]; if (!el) return { node: this.page, offset: 0 };
    let off = Math.max(0, Math.min(g - ls[idx].start, ls[idx].ln.text.length));
    const walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
    let last = null;
    for (let t = walker.nextNode(); t; t = walker.nextNode()) {
      if (off <= t.data.length) return { node: t, offset: off };
      off -= t.data.length; last = t;
    }
    return last ? { node: last, offset: last.data.length } : { node: el, offset: 0 };
  }

  #select(a, b = a) {
    if (a === Infinity) { const ls = linesOf(this.items); const l = ls[ls.length - 1]; a = b = l.start + l.ln.text.length; }
    const p = this.#domPoint(a); const q = b === a ? p : this.#domPoint(b);
    const r = document.createRange();
    r.setStart(p.node, p.offset); r.setEnd(q.node, q.offset);
    const s = getSelection(); s.removeAllRanges(); s.addRange(r);
  }

  #render(caretA = null, caretB = caretA) {
    this.page.innerHTML = renderItems(this.items);
    this.#number();
    if (caretA != null) { this.page.focus({ preventScroll: true }); this.#select(caretA, caretB); }
  }

  #number() {
    let n = 0;
    for (const el of this.page.children) {
      if (el.dataset?.kind === 'Numbered') el.dataset.n = ++n;
      else n = 0;
    }
  }

  // ---------- undo

  #snapshot() { const sel = this.#selection(); return { md: markdownFromItems(this.items), sel }; }
  #remember() { this.undo.push(this.#snapshot()); if (this.undo.length > 200) this.undo.shift(); this.redo = []; }

  undoStep(dir = -1) {
    const from = dir < 0 ? this.undo : this.redo; const to = dir < 0 ? this.redo : this.undo;
    if (!from.length) return;
    this.#read();
    to.push(this.#snapshot());
    const s = from.pop();
    this.items = itemsFromMarkdown(s.md);
    this.#render(s.sel?.a ?? 0, s.sel?.b ?? s.sel?.a ?? 0);
    this.#changed();
  }

  /** Runs a structural edit: remember for undo, edit the items, re-render, report the change. */
  #edit(fn) {
    const sel = this.#selection() ?? { a: 0, b: 0, collapsed: true };
    this.#remember();
    const caret = fn(this.items, sel) ?? sel;
    this.items = normalizeItems(this.items);
    this.#render(caret.a ?? caret, caret.b ?? caret.a ?? caret);
    this.lastInput = 0; // typing after a command is its own undo step
    this.#changed();
  }

  #changed() {
    clearTimeout(this.saveTimer);
    this.saveTimer = setTimeout(() => this.dispatchEvent(new Event('change')), 600);
    this.dispatchEvent(new Event('selection'));
  }

  flush() { clearTimeout(this.saveTimer); this.dispatchEvent(new Event('change')); }

  // ---------- commands (toolbar)

  state() {
    const sel = this.#selection();
    if (!sel) return null;
    const L = lineAt(this.items, sel.a);
    const styles = new Set();
    for (const st of ['Bold', 'Italic', 'Underline', 'Strike']) {
      try { if (document.queryCommandState({ Bold: 'bold', Italic: 'italic', Underline: 'underline', Strike: 'strikeThrough' }[st])) styles.add(st); } catch { /* ignore */ }
    }
    const pos = sel.collapsed ? Math.max(0, L.off - 1) : L.off;
    for (const r of L.ln.runs) if ((r.style === 'Code' || r.style === 'Link') && r.start <= pos && r.end > pos) styles.add(r.style);
    return { styles, kind: L.r < 0 ? L.item.kind : null, inTable: L.r >= 0, canUndo: this.undo.length > 0, canRedo: this.redo.length > 0 };
  }

  inline(style) {
    const sel = this.#selection();
    if (!sel) return;
    if (sel.collapsed && style !== 'Code') {
      // No selection: let the browser carry the style into what's typed next.
      document.execCommand({ Bold: 'bold', Italic: 'italic', Underline: 'underline', Strike: 'strikeThrough' }[style]);
      this.dispatchEvent(new Event('selection'));
      return;
    }
    if (sel.collapsed) return;
    this.#edit((items) => { toggleStyle(items, sel.a, sel.b, style); return sel; });
  }

  /** The link under the caret, if any. */
  linkAt() {
    const sel = this.#selection(); if (!sel) return null;
    const L = lineAt(this.items, sel.a);
    const pos = sel.collapsed ? Math.max(0, L.off - 1) : L.off;
    return L.ln.runs.find((r) => r.style === 'Link' && r.start <= pos && r.end > pos)?.url ?? null;
  }

  link(url) {
    this.page.focus();
    const sel = this.savedSel ?? this.#selection();
    this.savedSel = null;
    if (!sel) return;
    this.#edit((items) => {
      let { a, b } = sel;
      if (a === b) {
        // No selection: change the link under the caret, or insert the address as its own link.
        const L = lineAt(items, a);
        const run = L.ln.runs.find((r) => r.style === 'Link' && r.start <= L.off && r.end >= L.off);
        if (run) { a = L.start + run.start; b = L.start + run.end; }
        else if (url) { insertText(items, a, url); b = a + url.length; }
      }
      toggleStyle(items, a, b, 'Link', url);
      return { a: b, b };
    });
  }

  rememberSelection() { this.savedSel = this.#selection(); }

  kind(kind) {
    this.#edit((items, sel) => {
      const ps = parasIn(items, sel.a, sel.b);
      if (!ps.length) return sel;
      const all = ps.every((p) => p.kind === kind);
      for (const p of ps) { p.kind = all ? 'Body' : kind; p.checked = false; }
      return sel;
    });
  }

  /** H → H1 → H2 → H3 → normal, like the app. */
  heading() {
    this.#edit((items, sel) => {
      const ps = parasIn(items, sel.a, sel.b);
      const next = { H1: 'H2', H2: 'H3', H3: 'Body' }[ps[0]?.kind] ?? 'H1';
      for (const p of ps) { p.kind = next; p.checked = false; }
      return sel;
    });
  }

  insertTable() {
    this.#edit((items, sel) => {
      const L = lineAt(items, sel.a);
      const at = items.indexOf(L.item) + 1;
      const table = { type: 'table', rows: [[line('Column 1'), line('Column 2')], [line(), line()]] };
      items.splice(at, 0, table, paraItem());
      const start = linesOf(items).find((l) => l.item === table && l.r === 0 && l.c === 0).start;
      return { a: start, b: start + 'Column 1'.length };
    });
  }

  /** Table edits at the caret: addRow, addCol, delRow, delCol, delTable. */
  table(op) {
    this.#edit((items, sel) => {
      const L = lineAt(items, sel.a);
      if (L.r < 0) return sel;
      const t = L.item; const cols = t.rows[0].length;
      let r = L.r; let c = L.c;
      if (op === 'addRow') { t.rows.splice(r + 1, 0, Array.from({ length: cols }, () => line())); r++; }
      if (op === 'addCol') { t.rows.forEach((row) => row.splice(c + 1, 0, line())); c++; }
      if (op === 'delRow') { if (t.rows.length > 1) t.rows.splice(r, 1); else op = 'delTable'; r = Math.min(r, t.rows.length - 1); }
      if (op === 'delCol') { if (cols > 1) t.rows.forEach((row) => row.splice(c, 1)); else op = 'delTable'; c = Math.min(c, t.rows[0].length - 1); }
      if (op === 'delTable') {
        const i = items.indexOf(t);
        items.splice(i, 1);
        const prev = items[i - 1];
        const fixed = normalizeItems(items); items.length = 0; items.push(...fixed);
        const l = linesOf(items).find((x) => x.item === prev) ?? linesOf(items)[0];
        return l.start + l.ln.text.length;
      }
      const l = linesOf(items).find((x) => x.item === t && x.r === r && x.c === c);
      return l.start;
    });
  }

  // ---------- keyboard and input

  #keydown(e) {
    const mod = e.ctrlKey || e.metaKey;
    if (mod && !e.altKey) {
      const k = e.key.toLowerCase();
      if (k === 'z' && !e.shiftKey) { e.preventDefault(); this.undoStep(-1); return; }
      if (k === 'y' || (k === 'z' && e.shiftKey)) { e.preventDefault(); this.undoStep(1); return; }
      const map = { b: 'Bold', i: 'Italic', u: 'Underline' };
      if (map[k]) { e.preventDefault(); this.inline(map[k]); return; }
      if (k === 'k') { e.preventDefault(); this.dispatchEvent(new Event('linkrequest')); return; }
    }
    if (e.key === 'Tab') {
      e.preventDefault();
      const sel = this.#selection(); if (!sel) return;
      const L = lineAt(this.items, sel.a);
      if (L.r < 0) return;
      const ls = linesOf(this.items).filter((x) => x.item === L.item);
      const i = ls.findIndex((x) => x.r === L.r && x.c === L.c) + (e.shiftKey ? -1 : 1);
      if (i >= 0 && i < ls.length) this.#select(ls[i].start, ls[i].start + ls[i].ln.text.length);
      else if (!e.shiftKey) this.table('addRow');
      return;
    }
    if (e.isComposing) return;
    if (e.key === 'Enter') {
      e.preventDefault();
      const sel = this.#selection(); if (!sel) return;
      const L = lineAt(this.items, sel.a);
      if (L.r >= 0) { // in a table: Enter goes down a row
        const below = linesOf(this.items).find((x) => x.item === L.item && x.r === L.r + 1 && x.c === L.c);
        if (below) this.#select(below.start + below.ln.text.length);
        else this.table('addRow');
        return;
      }
      if (sel.collapsed && C.isList(L.item.kind) && L.item.text === '') { this.kind(L.item.kind); return; } // Enter on an empty item ends the list
      this.#edit((items) => { deleteRange(items, sel.a, sel.b); return splitAt(items, sel.a) ?? sel.a; });
      return;
    }
    if (e.key === 'Backspace' || e.key === 'Delete') {
      const sel = this.#selection(); if (!sel) return;
      if (!sel.collapsed) {
        const A = lineAt(this.items, sel.a); const B = lineAt(this.items, sel.b);
        if (A.ln !== B.ln) { e.preventDefault(); this.#edit((items) => { deleteRange(items, sel.a, sel.b); return sel.a; }); }
        return;
      }
      const L = lineAt(this.items, sel.a);
      if (e.key === 'Backspace' && L.off === 0) {
        e.preventDefault();
        if (L.r >= 0) return;
        if (L.item.kind !== 'Body') { this.#edit((items) => { const p = lineAt(items, sel.a).item; p.kind = 'Body'; p.checked = false; return sel.a; }); return; }
        const prev = this.items[this.items.indexOf(L.item) - 1];
        if (prev?.type === 'para') this.#edit((items) => { deleteRange(items, sel.a - 1, sel.a); return sel.a - 1; });
        else if (prev?.type === 'table' && L.item.text === '' && this.items.indexOf(L.item) < this.items.length - 1) {
          this.#edit((items) => { const p = lineAt(items, sel.a).item; const i = items.indexOf(p); const t = items[i - 1]; items.splice(i, 1); const l = linesOf(items).filter((x) => x.item === t).pop(); return l.start + l.ln.text.length; });
        }
        return;
      }
      if (e.key === 'Delete' && L.off === L.ln.text.length) {
        e.preventDefault();
        if (L.r >= 0) return;
        const next = this.items[this.items.indexOf(L.item) + 1];
        if (next?.type === 'para') this.#edit((items) => { deleteRange(items, sel.a, sel.a + 1); return sel.a; });
      }
    }
  }

  #beforeinput(e) {
    if (e.inputType === 'historyUndo') { e.preventDefault(); this.undoStep(-1); return; }
    if (e.inputType === 'historyRedo') { e.preventDefault(); this.undoStep(1); return; }
    if (e.inputType === 'insertParagraph' || e.inputType === 'insertLineBreak') { e.preventDefault(); return; }
    if (e.inputType.startsWith('format')) { e.preventDefault(); return; }
    // Typing over a selection that spans lines: delete it our way first, then let the text go in.
    if (e.inputType === 'insertText' || e.inputType === 'insertReplacementText' || e.inputType.startsWith('delete')) {
      const sel = this.#selection();
      if (sel && !sel.collapsed) {
        const A = lineAt(this.items, sel.a); const B = lineAt(this.items, sel.b);
        if (A.ln !== B.ln) {
          e.preventDefault();
          const data = e.data ?? (e.dataTransfer?.getData('text/plain') || '');
          this.#edit((items) => {
            deleteRange(items, sel.a, sel.b);
            return data && !e.inputType.startsWith('delete') ? insertText(items, sel.a, data).caret : sel.a;
          });
        }
      }
    }
    if (Date.now() - this.lastInput > 1200) this.#remember();
  }

  #input(e) {
    this.lastInput = Date.now();
    // Keep the page made only of paragraphs and tables.
    const stray = [...this.page.childNodes].some((n) => n.nodeType === 3 ? n.data.trim() : (n.tagName !== 'DIV' && n.tagName !== 'TABLE') || (n.tagName === 'DIV' && !n.classList.contains('para')));
    if (stray || !this.page.firstElementChild) {
      const sel = this.#selection();
      this.#render(sel?.a ?? 0);
    }
    // Markdown-style shortcuts at the start of a normal line: "- ", "1. ", "[] ", "> ", "# ".
    if (e.inputType === 'insertText' && e.data === ' ') {
      const sel = this.#selection();
      if (sel?.collapsed) {
        const L = lineAt(this.items, sel.a);
        if (L.r < 0 && L.item.kind === 'Body' && this.items.indexOf(L.item) > 0) {
          const before = L.item.text.slice(0, L.off);
          const kind = { '- ': 'Bullet', '* ': 'Bullet', '1. ': 'Numbered', '[] ': 'Check', '[ ] ': 'Check', '> ': 'Quote', '# ': 'H1', '## ': 'H2', '### ': 'H3' }[before];
          if (kind) {
            this.#edit((items) => { deleteRange(items, sel.a - before.length, sel.a); lineAt(items, sel.a - before.length).item.kind = kind; return sel.a - before.length; });
            return;
          }
        }
      }
    }
    this.#number();
    this.#changed();
  }

  #paste(e) {
    e.preventDefault();
    const text = (e.clipboardData?.getData('text/plain') || '').replace(/\r\n?/g, '\n');
    if (!text) return;
    const sel = this.#selection(); if (!sel) return;
    this.#edit((items) => { deleteRange(items, sel.a, sel.b); return insertText(items, sel.a, text).caret; });
  }

  #click(e) {
    const el = e.target.closest?.('.para[data-kind="Check"]');
    if (el && el.parentElement === this.page) {
      const box = el.getBoundingClientRect();
      if (e.clientX - box.left < 28) {
        e.preventDefault();
        this.#remember();
        if (el.hasAttribute('data-checked')) el.removeAttribute('data-checked'); else el.setAttribute('data-checked', '');
        this.#read();
        this.#changed();
        return;
      }
    }
    const a = e.target.closest?.('a[href]');
    if (a && (e.ctrlKey || e.metaKey)) { e.preventDefault(); window.open(a.href, '_blank', 'noopener'); }
  }
}
