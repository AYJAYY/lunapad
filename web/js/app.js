import { Store, matches } from './store.js';
import { Editor } from './editor.js';
import { titleOf, previewOf } from './codec.js';
import { toolIcon } from './icons.js';
import { logoSvg, docIcon, pinIcon, closeGlyph, menuGlyph, backGlyph, messageIcon, syncIcon, faviconHref, newNoteIcon, displayIcon } from './logo.js';

const $ = (id) => document.getElementById(id);
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);

const SCHEMES = [['Blue', 'Blue'], ['OliveGreen', 'Olive Green'], ['Silver', 'Silver'], ['RoyaleNoir', 'Royale Noir']];
const WALLPAPERS = [['Hill', 'Coastline'], ['Autumn', 'Harvest'], ['Azure', 'Still Water'], ['Night', 'Midnight'], ['None', '(None)']];
const PAIRED = { Blue: 'Hill', OliveGreen: 'Autumn', Silver: 'Azure', RoyaleNoir: 'Night' };
const THEME_COLOR = { Blue: '#0054E3', OliveGreen: '#889F60', Silver: '#C0C0D2', RoyaleNoir: '#121212' };

let store = null;
let editor = null;
let openId = null;
let query = '';
let lastDeleted = null;

// ---------------------------------------------------------------- appearance

function loadAppearance() {
  try { return { scheme: 'Blue', wallpaper: 'Hill', ...JSON.parse(localStorage.getItem('lunapad.appearance') || '{}') }; } catch { return { scheme: 'Blue', wallpaper: 'Hill' }; }
}
function applyAppearance(a) {
  document.body.dataset.scheme = a.scheme;
  document.body.dataset.wallpaper = a.wallpaper;
  document.querySelector('meta[name=theme-color]').content = THEME_COLOR[a.scheme];
}
let appearance = loadAppearance();
applyAppearance(appearance);
$('favicon').href = faviconHref();

function fillLogos(root = document) {
  root.querySelectorAll('.logo-slot').forEach((el) => { el.innerHTML = logoSvg(Number(el.dataset.size || 28)); });
}

// ---------------------------------------------------------------- dialogs and balloons

/** An XP window over everything. buttons: [{ label, default?, danger?, onClick? -> false keeps it open }]. */
function dialog({ title, body, buttons = [{ label: 'OK', default: true }], width, onClose }) {
  const back = document.createElement('div');
  back.className = 'dialog-backdrop';
  back.innerHTML = `<div class="dialog" role="dialog" aria-label="${esc(title)}" ${width ? `style="width:min(${width}px,100%)"` : ''}>
    <div class="titlebar title-gradient"><span class="title-text">${esc(title)}</span><button class="caption red" aria-label="Close">${closeGlyph}</button></div>
    <div class="body"></div><div class="buttons"></div></div>`;
  const bodyEl = back.querySelector('.body');
  if (typeof body === 'string') bodyEl.innerHTML = body; else bodyEl.append(body);
  const close = () => { back.remove(); document.removeEventListener('keydown', onKey); onClose?.(); };
  const onKey = (e) => {
    if (e.key === 'Escape') close();
    if (e.key === 'Enter' && !e.target.closest('textarea')) { const d = buttons.find((b) => b.default); if (d) { e.preventDefault(); run(d); } }
  };
  const run = async (b) => { if ((await b.onClick?.(bodyEl)) !== false) close(); };
  for (const b of buttons) {
    const el = document.createElement('button');
    el.className = `xp-btn${b.default ? ' default' : ''}${b.danger ? ' danger' : ''}`;
    el.textContent = b.label;
    el.onclick = () => run(b);
    back.querySelector('.buttons').append(el);
  }
  back.querySelector('.caption').onclick = close;
  back.addEventListener('mousedown', (e) => { if (e.target === back) close(); });
  document.addEventListener('keydown', onKey);
  document.body.append(back);
  (bodyEl.querySelector('input, select') || back.querySelector('.xp-btn.default'))?.focus();
  fillLogos(back);
  return { el: back, close };
}

function message(title, text, kind = 'info') {
  dialog({ title, body: `<div class="msg">${messageIcon(kind)}<div>${esc(text).replace(/\n/g, '<br>')}</div></div>` });
}

let balloonTimer;
function balloon(text, action) {
  document.querySelector('.balloon')?.remove();
  clearTimeout(balloonTimer);
  const el = document.createElement('div');
  el.className = 'balloon';
  el.innerHTML = `<span class="i">i</span><span>${esc(text)}</span>`;
  if (action) {
    const b = document.createElement('button');
    b.className = 'link'; b.textContent = action.label;
    b.onclick = () => { el.remove(); action.onClick(); };
    el.append(b);
  }
  document.body.append(el);
  balloonTimer = setTimeout(() => el.remove(), action ? 6000 : 3500);
}

// ---------------------------------------------------------------- list

function formatDate(ms) {
  const d = new Date(ms); const now = new Date();
  const day = (x) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime();
  const diff = Math.round((day(now) - day(d)) / 864e5);
  if (diff === 0) return d.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
  if (diff === 1) return 'Yesterday';
  return d.toLocaleDateString([], { month: 'short', day: 'numeric', ...(d.getFullYear() !== now.getFullYear() ? { year: 'numeric' } : {}) });
}

function renderList() {
  const notes = store.list().filter((n) => matches(n, query));
  const box = $('noteList');
  const searching = !!query.trim();
  const groups = searching ? [['Results', notes]] : [['Pinned', notes.filter((n) => n.pinned)], ['Notes', notes.filter((n) => !n.pinned)]];
  let html = '';
  for (const [name, list] of groups) {
    if (!list.length && (name === 'Pinned' || searching === false && notes.length)) continue;
    html += `<div class="group"><div class="task-header">${name}<span class="chev">︾</span></div>`;
    if (!list.length) {
      html += `<div class="empty-panel"><b>${searching ? 'No matches' : 'No notes yet'}</b><span>${searching ? 'Try a different word.' : 'Press new to jot something down.'}</span></div>`;
    }
    for (const n of list) {
      html += `<div class="row${n.id === openId ? ' selected' : ''}" data-id="${esc(n.id)}" tabindex="0">
        ${docIcon}
        <div class="meta"><div class="title">${esc(titleOf(n.body))}</div>${previewOf(n.body) ? `<div class="preview">${esc(previewOf(n.body))}</div>` : ''}</div>
        <span class="date">${formatDate(n.updated)}</span>
        <button class="pin-btn${n.pinned ? ' on' : ''}" data-pin="${esc(n.id)}" title="${n.pinned ? 'Unpin' : 'Pin'}">${pinIcon}</button>
      </div>`;
    }
    html += '</div>';
  }
  box.innerHTML = html;
}

$('noteList').addEventListener('click', (e) => {
  const pin = e.target.closest('[data-pin]');
  if (pin) { e.stopPropagation(); store.togglePin(pin.dataset.pin); return; }
  const row = e.target.closest('.row');
  if (row) openNote(row.dataset.id);
});
$('noteList').addEventListener('keydown', (e) => {
  const row = e.target.closest('.row');
  if (!row) return;
  if (e.key === 'Enter') openNote(row.dataset.id);
  if (e.key === 'Delete') deleteNote(row.dataset.id);
});
$('search').addEventListener('input', (e) => { query = e.target.value; $('clearSearch').hidden = !query; renderList(); });
$('clearSearch').onclick = (e) => { e.preventDefault(); $('search').value = ''; query = ''; $('clearSearch').hidden = true; renderList(); };

// ---------------------------------------------------------------- editor window

function saveOpen() {
  if (!openId || !editor) return;
  const md = editor.markdown();
  if (md === editor.saved && store.get(openId)) return;
  store.save(openId, md);
  editor.markSaved(md);
  updateWindow();
}

function updateWindow() {
  const n = store.get(openId);
  const md = editor.saved;
  $('winTitle').textContent = `${titleOf(md)} - Lunapad`;
  document.title = `${titleOf(md)} - Lunapad`;
  setTask(`${titleOf(md)} - Lunapad`);
  $('pinBtn').textContent = n?.pinned ? 'Pinned' : 'Pin';
  $('pinBtn').classList.toggle('active', !!n?.pinned);
  $('pinBtn').disabled = !n;
  $('deleteBtn').disabled = !n;
}

function openNote(id, { isNew = false } = {}) {
  if (openId) saveOpen();
  openId = id;
  const n = store.get(id);
  $('editorWin').hidden = false; $('emptyHint').hidden = true;
  document.body.classList.add('editing');
  editor.load(n?.body ?? '', { focusEnd: isNew });
  if (!isNew) $('page').blur();
  updateWindow();
  renderList();
  if (history.state?.note !== id) history.pushState({ note: id }, '');
  if (isNew) $('page').focus();
}

function closeNote({ fromHistory = false } = {}) {
  if (!openId) return;
  saveOpen();
  openId = null;
  $('editorWin').hidden = true; $('emptyHint').hidden = false;
  document.body.classList.remove('editing');
  document.title = 'Lunapad';
  setTask('Lunapad');
  renderList();
  if (!fromHistory && history.state?.note) history.back();
}

function deleteNote(id) {
  if (id === openId) { editor.flush(); saveOpen(); }
  if (!store.get(id)) { if (id === openId) closeNote(); return; }
  store.remove(id);
  lastDeleted = id;
  if (id === openId) closeNote();
  balloon('Note deleted', { label: 'Undo', onClick: () => { store.restore(lastDeleted); } });
}

window.addEventListener('popstate', (e) => {
  if (!e.state?.note) closeNote({ fromHistory: true });
  else if (e.state.note !== openId) openNote(e.state.note);
});

function newNote() { restore(); openNote(crypto.randomUUID(), { isNew: true }); }

// The taskbar button for the Lunapad window: shows what's open; clicking minimises or restores, as in XP.
function setTask(label) { $('taskLabel').textContent = label; $('taskBtn').title = label; }
function restore() { document.body.classList.remove('minimized'); $('taskBtn').classList.add('active'); }
function toggleMinimized() {
  if (document.body.classList.contains('minimized')) restore();
  else { if (openId) { editor.flush(); saveOpen(); } document.body.classList.add('minimized'); $('taskBtn').classList.remove('active'); }
}

function refreshToolbar() {
  const st = editor.state();
  for (const b of document.querySelectorAll('#toolbar .tool')) {
    const cmd = b.dataset.cmd;
    b.classList.toggle('on', !!st && (st.styles.has(cmd) || st.kind === cmd || (cmd === 'heading' && /^H\d$/.test(st.kind || ''))));
    if (cmd === 'heading') b.textContent = /^H\d$/.test(st?.kind || '') ? st.kind : 'H';
    if (cmd === 'undo') b.disabled = !st?.canUndo && !editor.undo.length;
    if (cmd === 'redo') b.disabled = !editor.redo.length;
  }
  $('tableTools').hidden = !st?.inTable;
}

function linkDialog() {
  editor.rememberSelection();
  const current = editor.linkAt() ?? '';
  dialog({
    title: 'Insert Hyperlink',
    body: `<label style="display:block">Address:<br><input id="linkUrl" type="url" value="${esc(current)}" placeholder="https://" style="width:100%;margin-top:4px;padding:4px;border:1px solid var(--field-border);font:inherit"></label>
           <p style="color:var(--text2);font-size:12px;margin:8px 0 0">Leave it empty to remove the link.</p>`,
    buttons: [
      { label: 'OK', default: true, onClick: (b) => { let u = b.querySelector('#linkUrl').value.trim(); if (u && !/^[a-z][a-z0-9+.-]*:/i.test(u)) u = 'https://' + u; editor.link(u); } },
      { label: 'Cancel' },
    ],
  });
}

function setupEditor() {
  editor = new Editor($('page'));
  editor.addEventListener('change', () => saveOpen());
  editor.addEventListener('selection', refreshToolbar);
  editor.addEventListener('linkrequest', linkDialog);
  // Toolbar buttons must not take focus from the page.
  $('toolbar').addEventListener('mousedown', (e) => { if (e.target.closest('.tool')) e.preventDefault(); });
  $('toolbar').addEventListener('click', (e) => {
    const b = e.target.closest('.tool'); if (!b || b.disabled) return;
    const cmd = b.dataset.cmd;
    if (!editor.hasFocus()) $('page').focus();
    if (cmd === 'undo') editor.undoStep(-1);
    else if (cmd === 'redo') editor.undoStep(1);
    else if (['Bold', 'Italic', 'Underline', 'Strike', 'Code'].includes(cmd)) editor.inline(cmd);
    else if (cmd === 'link') linkDialog();
    else if (cmd === 'heading') editor.heading();
    else if (['Bullet', 'Numbered', 'Check', 'Quote'].includes(cmd)) editor.kind(cmd);
    else if (cmd === 'table') editor.insertTable();
    else editor.table(cmd);
    refreshToolbar();
  });
  for (const b of document.querySelectorAll('#toolbar [data-icon]')) b.insertAdjacentHTML('afterbegin', toolIcon(b.dataset.icon));
  $('closeBtn').innerHTML = closeGlyph;
  $('closeBtn').onclick = () => closeNote();
  $('backBtn').innerHTML = backGlyph;
  $('backBtn').onclick = () => closeNote();
  $('pinBtn').onclick = () => { saveOpen(); store.togglePin(openId); updateWindow(); };
  $('deleteBtn').onclick = () => deleteNote(openId);
  window.addEventListener('beforeunload', () => { if (openId) { editor.flush(); saveOpen(); } });
}

// ---------------------------------------------------------------- sync status

function renderTray() {
  const s = store.state;
  const icon = s === 'busy' ? 'busy' : s === 'offline' ? 'offline' : s === 'error' ? 'error' : 'ok';
  const since = store.lastSynced ? `Last synchronized ${new Date(store.lastSynced).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })}` : 'Not synchronized yet';
  const label = s === 'busy' ? 'Synchronizing…' : s === 'offline' ? `Offline. Changes are kept here and sent when you're back online.` : s === 'error' ? `Sync problem: ${store.error}` : since;
  $('syncTray').innerHTML = syncIcon(icon);
  $('syncTray').title = `${store.email}\n${label}`;
  const dirty = openId && store.get(openId)?.dirty;
  $('saveStatus').textContent = s === 'offline' ? 'Offline' : dirty ? 'Saving…' : store.get(openId) ? 'Saved' : '';
}

function tick() { $('clock').textContent = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }); }

// ---------------------------------------------------------------- Start menu

function startMenu() {
  restore();
  if (document.querySelector('.overlay')) { document.querySelector('.overlay').remove(); return; }
  const o = document.createElement('div');
  o.className = 'overlay';
  o.innerHTML = `<div class="start-menu title-gradient">
    <header><div class="tile"><span class="logo-slot" data-size="38"></span></div><span class="title-text" style="font-size:18px">${esc(store.email)}</span></header>
    <div class="orange"></div>
    <div class="cols">
      <div class="left">
        <button class="item bold" data-act="new"><span class="ico">${newNoteIcon}</span>New note</button>
        <div class="rule"></div>
        <button class="item" data-act="sync"><span class="ico">${syncIcon('ok')}</span><span>Synchronize now<small>${store.lastSynced ? 'Last: ' + new Date(store.lastSynced).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }) : 'Not yet'}</small></span></button>
      </div>
      <div class="right">
        <button class="item" data-act="display"><span class="ico">${displayIcon}</span>Display Properties</button>
        <button class="item" data-act="about"><span class="ico">${messageIcon('info')}</span>About Lunapad</button>
      </div>
    </div>
    <footer>
      <button data-act="signout"><span class="caption" style="background:linear-gradient(#F7C58E,#E8892B 55%,#C2600E)">${closeGlyph}</span>Sign out</button>
      <button data-act="close"><span class="caption red">${closeGlyph}</span>Close</button>
    </footer></div>`;
  o.addEventListener('click', async (e) => {
    const act = e.target.closest('[data-act]')?.dataset.act;
    if (!act && e.target.closest('.start-menu')) return;
    o.remove();
    if (act === 'new') newNote();
    if (act === 'sync') { await store.sync(); if (store.state === 'idle') balloon('Your notes are up to date.'); else if (store.error) message('Synchronize', store.error, 'error'); }
    if (act === 'display') displayProperties();
    if (act === 'about') about();
    if (act === 'signout') signOut();
  });
  document.body.append(o);
  fillLogos(o);
}

function displayProperties() {
  const start = { ...appearance };
  let draft = { ...appearance };
  const body = document.createElement('div');
  const render = (tab) => {
    body.innerHTML = `<div class="tabs"><button class="tab${tab === 'a' ? ' on' : ''}" data-tab="a">Appearance</button><button class="tab${tab === 'd' ? ' on' : ''}" data-tab="d">Desktop</button></div>
      <div class="tabpanel">${tab === 'a' ? `
        <div class="preview-win"><div class="titlebar title-gradient"><span class="title-text" style="font-size:13px">Active Window</span><span class="caption red" style="width:18px;height:18px">${closeGlyph}</span></div>
          <div class="inner"><span class="xp-btn default" style="display:inline-grid;place-items:center">OK</span><div class="task-header" style="flex:1;border-radius:3px 3px 0 0">Notes</div></div></div>
        <fieldset class="group-box"><legend>Color scheme</legend>
          ${SCHEMES.map(([k, l]) => `<label class="radio"><input type="radio" name="scheme" value="${k}"${draft.scheme === k ? ' checked' : ''}>${l}</label>`).join('')}
        </fieldset>` : `
        <div class="monitor"><div class="screen"></div></div>
        <fieldset class="group-box"><legend>Background</legend><div class="wp-list">
          ${WALLPAPERS.map(([k, l]) => `<button class="wp-choice${draft.wallpaper === k ? ' on' : ''}" data-wp="${k}"><div class="thumb" style="${k === 'None' ? 'background:linear-gradient(var(--pane0),var(--pane1))' : `background-image:url(img/wp_${k.toLowerCase()}_wide.webp)`}"></div>${l}</button>`).join('')}
        </div></fieldset>`}</div>`;
    fillLogos(body);
  };
  body.addEventListener('click', (e) => {
    const t = e.target.closest('[data-tab]'); if (t) render(t.dataset.tab);
    const w = e.target.closest('[data-wp]'); if (w) { draft.wallpaper = w.dataset.wp; applyAppearance(draft); render('d'); }
  });
  body.addEventListener('change', (e) => {
    if (e.target.name === 'scheme') { draft = { scheme: e.target.value, wallpaper: PAIRED[e.target.value] }; applyAppearance(draft); }
  });
  render('a');
  dialog({
    title: 'Display Properties', body, width: 420,
    buttons: [
      { label: 'OK', default: true, onClick: () => { appearance = draft; localStorage.setItem('lunapad.appearance', JSON.stringify(appearance)); applyAppearance(appearance); } },
      { label: 'Cancel', onClick: () => applyAppearance(start) },
    ],
    onClose: () => applyAppearance(appearance),
  });
}

function about() {
  const body = document.createElement('div');
  body.style.margin = '-16px -16px 0';
  body.innerHTML = `<div class="about-banner"><span class="logo-slot" data-size="64"></span><span class="wordmark">Lunapad</span></div>
    <div class="about-text" style="padding:12px 16px 0">
      <p><b>Lunapad</b> for the web</p>
      <p>A fast, simple notes app, dressed in the Windows XP look. Your notes sync with the Lunapad app on Android.</p>
      <p>Signed in as ${esc(store.email)}</p>
      <p><a href="https://github.com/AYJAYY/lunapad" target="_blank" rel="noopener" style="color:var(--link)">github.com/AYJAYY/lunapad</a></p>
      <p class="small">Lunapad is not affiliated with or endorsed by Microsoft. Windows and Windows XP are trademarks of Microsoft Corporation. The wallpapers, icons and logo are original artwork.</p>
    </div>`;
  dialog({ title: 'About Lunapad', body, width: 420 });
}

async function signOut() {
  if (openId) closeNote();
  const unsent = [...store.notes.values()].filter((n) => n.dirty).length;
  const go = async () => {
    await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' }).catch(() => {});
    Store.clear();
    location.reload();
  };
  if (unsent) {
    dialog({
      title: 'Sign out',
      body: `<div class="msg">${messageIcon('warning')}<div>${unsent} change${unsent > 1 ? 's haven\'t' : ' hasn\'t'} reached the server yet. Signing out now removes ${unsent > 1 ? 'them' : 'it'} from this browser.</div></div>`,
      buttons: [{ label: 'Sync first', default: true, onClick: async () => { await store.sync(); signOut(); } }, { label: 'Sign out', danger: true, onClick: go }, { label: 'Cancel' }],
    });
  } else go();
}

// ---------------------------------------------------------------- sign-in

async function api(path, body) {
  const r = await fetch(path, body ? { method: 'POST', credentials: 'same-origin', headers: { 'content-type': 'application/json' }, body: JSON.stringify(body) } : { credentials: 'same-origin' });
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error(data.error || `Error ${r.status}`);
  return data;
}

function showLogon(config) {
  $('logon').hidden = false; $('app').hidden = true;
  fillLogos($('logon'));
  const fail = (e) => { $('logonError').hidden = false; $('logonError').textContent = e.message; };
  const done = async (body, path) => {
    try { const me = await api(path, body); start(me.email); } catch (e) { fail(e); }
  };
  if (config.devLogin) {
    $('devLogin').hidden = false;
    $('devLogin').onclick = () => done({ email: 'dev@localhost', client: 'web' }, '/api/auth/dev');
  }
  if (!config.googleClientId) { if (!config.devLogin) fail(new Error('This server has no Google client ID set up yet.')); return; }
  const s = document.createElement('script');
  s.src = 'https://accounts.google.com/gsi/client';
  s.onload = () => {
    google.accounts.id.initialize({
      client_id: config.googleClientId,
      callback: (resp) => done({ idToken: resp.credential, client: 'web' }, '/api/auth/google'),
      ux_mode: 'popup',
    });
    google.accounts.id.renderButton($('googleButton'), { theme: 'filled_blue', size: 'large', text: 'signin_with', shape: 'rectangular', width: 260 });
  };
  s.onerror = () => fail(new Error("Couldn't reach Google. Check your connection."));
  document.head.append(s);
}

function start(email) {
  $('logon').hidden = true; $('app').hidden = false;
  fillLogos($('app'));
  $('menuBtn').innerHTML = menuGlyph;
  store = new Store(email);
  setupEditor();
  store.addEventListener('change', (e) => {
    renderList(); renderTray();
    const { remote = [], conflicts = 0 } = e.detail;
    if (openId && remote.includes(openId)) {
      const n = store.get(openId);
      if (n?.deleted) { closeNote(); balloon('This note was deleted on another device.'); }
      else if (n && !editor.dirty && n.body !== editor.saved) editor.replace(n.body);
      if (n) updateWindow();
    }
    if (conflicts) balloon(`A note was changed in two places. Both versions were kept.`);
  });
  store.addEventListener('state', renderTray);
  store.addEventListener('signedout', () => location.reload());
  $('newBtn').onclick = newNote;
  $('menuBtn').onclick = startMenu;
  $('taskBtn').onclick = toggleMinimized;
  $('syncTray').onclick = () => store.sync();
  renderList(); renderTray(); tick();
  setInterval(tick, 15_000);
  store.sync();
  setInterval(() => { if (document.visibilityState === 'visible') store.sync(); }, 20_000);
  document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') store.sync(); else if (openId) { editor.flush(); saveOpen(); } });
  window.addEventListener('online', () => store.sync());
  history.replaceState({}, '');
  document.addEventListener('keydown', (e) => {
    if (e.altKey && e.key.toLowerCase() === 'n') { e.preventDefault(); newNote(); }
    if (e.key === 'Escape' && openId && !document.querySelector('.dialog-backdrop, .overlay')) closeNote();
  });
}

(async function boot() {
  let config = { googleClientId: null, devLogin: false };
  try { config = await api('/api/config'); } catch { /* offline: try cached session below */ }
  try {
    const me = await api('/api/me');
    start(me.email);
  } catch (e) {
    // Offline with notes cached from before: open them anyway; sync resumes when back.
    const cached = JSON.parse(localStorage.getItem('lunapad.notes.v1') || 'null');
    if (cached?.email && navigator.onLine === false) start(cached.email);
    else showLogon(config);
  }
})();
