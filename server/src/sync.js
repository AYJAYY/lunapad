import { randomUUID } from 'node:crypto';

/**
 * Sync works on revisions, not clocks. Every change the server stores gets the user's next rev. A device
 * sends each changed note with `baseRev`, the rev it last saw for it:
 *  - unknown note, or baseRev == current rev  -> accepted (fast-forward)
 *  - otherwise both sides changed it          -> merged when possible, else the device's version is kept
 *    as a new "conflicted copy" note beside the server's. Nothing is lost silently.
 */

const MAX_BODY = 512 * 1024;

/** Validates one incoming change; throws with a message on bad input. */
export function cleanChange(c) {
  if (!c || typeof c !== 'object') throw new Error('bad change');
  const id = String(c.id ?? '');
  if (!/^[A-Za-z0-9-]{8,64}$/.test(id)) throw new Error('bad note id');
  const body = String(c.body ?? '');
  if (body.length > MAX_BODY) throw new Error('note too large');
  const int = (v) => (Number.isFinite(Number(v)) ? Math.trunc(Number(v)) : 0);
  return {
    id, body,
    pinned: c.pinned ? 1 : 0,
    deleted: c.deleted ? 1 : 0,
    created: int(c.created) || Date.now(),
    updated: int(c.updated) || Date.now(),
    baseRev: Math.max(0, int(c.baseRev)),
  };
}

/** The device's version, renamed so it reads as a copy. */
export function conflictCopy(body) {
  const nl = body.indexOf('\n');
  const first = nl < 0 ? body : body.slice(0, nl);
  const rest = nl < 0 ? '' : body.slice(nl);
  if (first.trim() === '' || first.trimStart().startsWith('|')) return 'Conflicted copy\n' + body;
  return first + ' (conflicted copy)' + rest;
}

/**
 * Decides what to store for a change against the current server note (or null).
 * Returns { status, write?: note fields to store under the same id, copy?: body of a new note }.
 */
export function decide(server, c) {
  if (!server) return { status: 'accepted', write: c };
  if (c.baseRev === server.rev) return { status: 'accepted', write: c };
  // Both changed it.
  if (c.body === server.body) {
    const pinned = c.updated > server.updated ? c.pinned : server.pinned;
    const deleted = c.deleted && server.deleted ? 1 : 0; // an edit (or keep) beats a delete
    if (pinned === server.pinned && deleted === server.deleted) return { status: 'merged' };
    return { status: 'merged', write: { ...server, pinned, deleted, updated: Math.max(c.updated, server.updated) } };
  }
  if (c.deleted && !server.deleted) return { status: 'kept-server' }; // deleted here, edited elsewhere: keep the edit
  if (!c.deleted && server.deleted) return { status: 'accepted', write: { ...c, deleted: 0 } }; // edited here, deleted elsewhere
  if (c.deleted && server.deleted) return { status: 'merged' };
  return { status: 'conflict', copy: c };
}

/** Builds the sync function for a database. */
export function makeSync(db) {
  const getUser = db.prepare('SELECT rev FROM users WHERE id = ?');
  const setUserRev = db.prepare('UPDATE users SET rev = ? WHERE id = ?');
  const getNote = db.prepare('SELECT * FROM notes WHERE user_id = ? AND id = ?');
  const upsert = db.prepare(`
    INSERT INTO notes (user_id, id, body, pinned, deleted, created, updated, rev)
    VALUES (@user_id, @id, @body, @pinned, @deleted, @created, @updated, @rev)
    ON CONFLICT (user_id, id) DO UPDATE SET body = @body, pinned = @pinned, deleted = @deleted,
      created = @created, updated = @updated, rev = @rev`);
  const since = db.prepare('SELECT id, body, pinned, deleted, created, updated, rev FROM notes WHERE user_id = ? AND rev > ? ORDER BY rev');
  const one = db.prepare('SELECT id, body, pinned, deleted, created, updated, rev FROM notes WHERE user_id = ? AND id = ?');

  const run = db.transaction((userId, sinceRev, changes) => {
    let rev = getUser.get(userId).rev;
    const results = [];
    const touched = new Set();
    for (const raw of changes) {
      const c = cleanChange(raw);
      const server = getNote.get(userId, c.id) ?? null;
      const d = decide(server, c);
      const result = { id: c.id, status: d.status };
      if (d.write) {
        rev++;
        upsert.run({ user_id: userId, id: c.id, body: d.write.body, pinned: d.write.pinned, deleted: d.write.deleted,
          created: server?.created ?? d.write.created, updated: d.write.updated, rev });
      }
      if (d.copy) {
        rev++;
        const copyId = randomUUID();
        upsert.run({ user_id: userId, id: copyId, body: conflictCopy(d.copy.body), pinned: d.copy.pinned, deleted: 0,
          created: Date.now(), updated: d.copy.updated, rev });
        result.copyId = copyId;
        touched.add(copyId);
      }
      result.rev = getNote.get(userId, c.id)?.rev ?? 0;
      touched.add(c.id);
      results.push(result);
    }
    setUserRev.run(rev, userId);
    const notes = since.all(userId, sinceRev);
    // Notes the device sent but that didn't change here (or are older than `since`) are still returned,
    // so it always learns the current state of everything it touched.
    const have = new Set(notes.map((n) => n.id));
    for (const id of touched) if (!have.has(id)) { const n = one.get(userId, id); if (n) notes.push(n); }
    return {
      rev,
      results,
      notes: notes.map((n) => ({ ...n, pinned: !!n.pinned, deleted: !!n.deleted })),
    };
  });

  return (userId, body) => {
    const sinceRev = Math.max(0, Math.trunc(Number(body?.since) || 0));
    const changes = Array.isArray(body?.changes) ? body.changes : [];
    if (changes.length > 5000) throw new Error('too many changes');
    return run(userId, sinceRev, changes);
  };
}
