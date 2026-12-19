// Notes in memory, kept in localStorage, and synced with the server.
// Each note: { id, body, pinned, deleted, created, updated, rev, dirty }.
// `rev` is the server revision this copy is based on (sent as baseRev), `dirty` means it has local changes.

const KEY = 'lunapad.notes.v1';

export class Store extends EventTarget {
  constructor(email) {
    super();
    this.email = email;
    this.notes = new Map();
    this.since = 0;
    this.lastSynced = 0;
    this.state = 'idle'; // idle | busy | offline | error
    this.error = null;
    this.running = null;
    this.load();
  }

  load() {
    try {
      const saved = JSON.parse(localStorage.getItem(KEY) || 'null');
      if (saved && saved.email === this.email) {
        this.since = saved.since || 0;
        for (const n of saved.notes || []) this.notes.set(n.id, n);
      }
    } catch { /* start fresh */ }
  }

  persist() {
    try {
      localStorage.setItem(KEY, JSON.stringify({ email: this.email, since: this.since, notes: [...this.notes.values()] }));
    } catch { /* storage full or blocked: the server still has everything that synced */ }
  }

  static clear() { localStorage.removeItem(KEY); }

  changed(detail = {}) { this.persist(); this.dispatchEvent(new CustomEvent('change', { detail })); }

  /** Live notes, pinned first, newest first. */
  list() {
    return [...this.notes.values()].filter((n) => !n.deleted)
      .sort((a, b) => (b.pinned - a.pinned) || (b.updated - a.updated));
  }

  get(id) { return this.notes.get(id); }

  /** Saves a body for a note, creating it if needed. A blank body deletes it (as in the app). */
  save(id, body) {
    const now = Date.now();
    const n = this.notes.get(id);
    if (!n) {
      if (!body.trim()) return;
      this.notes.set(id, { id, body, pinned: false, deleted: false, created: now, updated: now, rev: 0, dirty: true });
    } else if (n.body !== body) {
      Object.assign(n, { body, updated: now, dirty: true, deleted: !body.trim() });
    } else return;
    this.changed({ id });
    this.soon();
  }

  update(id, fields) {
    const n = this.notes.get(id);
    if (!n) return;
    Object.assign(n, fields, { updated: Date.now(), dirty: true });
    this.changed({ id });
    this.soon();
  }

  togglePin(id) { const n = this.notes.get(id); if (n) this.update(id, { pinned: !n.pinned }); }
  remove(id) { this.update(id, { deleted: true }); }
  restore(id) { this.update(id, { deleted: false }); }

  /** Sync shortly after a change, so a burst of typing is one request. */
  soon(ms = 1500) {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.sync(), ms);
  }

  setState(state, error = null) {
    this.state = state; this.error = error;
    this.dispatchEvent(new CustomEvent('state'));
  }

  /** One round trip: send what changed here, take what changed elsewhere. Never runs twice at once. */
  async sync() {
    if (this.running) { this.again = true; return this.running; }
    this.running = this.#sync().finally(() => {
      this.running = null;
      if (this.again) { this.again = false; this.soon(200); }
    });
    return this.running;
  }

  async #sync() {
    const dirty = [...this.notes.values()].filter((n) => n.dirty);
    const sent = new Map(dirty.map((n) => [n.id, n.updated]));
    this.setState('busy');
    let res;
    try {
      const r = await fetch('/api/sync', {
        method: 'POST', credentials: 'same-origin',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({
          since: this.since,
          changes: dirty.map((n) => ({ id: n.id, body: n.body, pinned: n.pinned, deleted: n.deleted, created: n.created, updated: n.updated, baseRev: n.rev })),
        }),
      });
      if (r.status === 401) { this.dispatchEvent(new Event('signedout')); this.setState('error', 'Signed out'); return; }
      res = await r.json();
      if (!r.ok) throw new Error(res.error || `Server error ${r.status}`);
    } catch (e) {
      this.setState(navigator.onLine === false || e instanceof TypeError ? 'offline' : 'error', e.message);
      return;
    }

    const results = new Map(res.results.map((x) => [x.id, x]));
    const touched = [];
    for (const s of res.notes) {
      const local = this.notes.get(s.id);
      const fromServer = { id: s.id, body: s.body, pinned: s.pinned, deleted: s.deleted, created: s.created, updated: s.updated, rev: s.rev, dirty: false };
      if (local?.dirty) {
        if (sent.has(s.id) && local.updated === sent.get(s.id)) { this.notes.set(s.id, fromServer); touched.push(s.id); }
        else if (sent.has(s.id) && results.get(s.id)?.status === 'accepted') local.rev = s.rev; // edited again meanwhile: build on what was accepted
        // else: changed here and not sent yet; the next sync sends it against its old base.
      } else {
        this.notes.set(s.id, fromServer);
        touched.push(s.id);
      }
    }
    this.since = res.rev;
    this.lastSynced = Date.now();
    this.changed({ remote: touched, conflicts: res.results.filter((x) => x.status === 'conflict').length });
    this.setState('idle');
  }
}

/** Search like the app: every word must start a word somewhere in the note. */
export function matches(note, query) {
  const terms = query.toLowerCase().split(/\s+/).map((t) => t.replace(/[^\p{L}\p{N}]/gu, '')).filter(Boolean);
  if (!terms.length) return true;
  const words = note.body.toLowerCase().split(/[^\p{L}\p{N}]+/u);
  return terms.every((t) => words.some((w) => w.startsWith(t)));
}
