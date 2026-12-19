import { test } from 'node:test';
import assert from 'node:assert/strict';
import { openDb } from '../src/db.js';
import { makeSync, conflictCopy, decide } from '../src/sync.js';
import { createApp } from '../src/app.js';
import { loadConfig } from '../src/config.js';

const ID = 'aaaaaaaa-0000-0000-0000-000000000001';

function setup() {
  const db = openDb(':memory:');
  db.prepare("INSERT INTO users (email, created) VALUES ('a@x.com', 0), ('b@x.com', 0)").run();
  return makeSync(db);
}
const note = (over = {}) => ({ id: ID, body: 'Hello\nworld', pinned: false, deleted: false, created: 1, updated: 10, baseRev: 0, ...over });

test('new notes are accepted and come back with a rev', () => {
  const sync = setup();
  const r = sync(1, { since: 0, changes: [note()] });
  assert.equal(r.rev, 1);
  assert.deepEqual(r.results, [{ id: ID, status: 'accepted', rev: 1 }]);
  assert.equal(r.notes.length, 1);
  assert.equal(r.notes[0].body, 'Hello\nworld');
  assert.equal(r.notes[0].pinned, false);
});

test('fast-forward when baseRev matches', () => {
  const sync = setup();
  sync(1, { since: 0, changes: [note()] });
  const r = sync(1, { since: 1, changes: [note({ body: 'Hello\nthere', baseRev: 1, updated: 20 })] });
  assert.equal(r.results[0].status, 'accepted');
  assert.equal(r.notes[0].body, 'Hello\nthere');
  assert.equal(r.notes[0].rev, 2);
});

test('since only returns newer changes, users are separate', () => {
  const sync = setup();
  sync(1, { since: 0, changes: [note()] });
  sync(1, { since: 1, changes: [note({ id: 'bbbbbbbb-0000', body: 'Two' })] });
  assert.deepEqual(sync(1, { since: 1, changes: [] }).notes.map((n) => n.body), ['Two']);
  assert.equal(sync(2, { since: 0, changes: [] }).notes.length, 0);
});

test('a stale edit becomes a conflicted copy; the server version stays', () => {
  const sync = setup();
  sync(1, { since: 0, changes: [note()] });                                   // rev 1
  sync(1, { since: 1, changes: [note({ body: 'Hello\nfrom A', baseRev: 1 })] }); // rev 2
  const r = sync(1, { since: 1, changes: [note({ body: 'Hello\nfrom B', baseRev: 1 })] });
  assert.equal(r.results[0].status, 'conflict');
  const byId = Object.fromEntries(r.notes.map((n) => [n.id, n]));
  assert.equal(byId[ID].body, 'Hello\nfrom A');
  assert.equal(byId[r.results[0].copyId].body, 'Hello (conflicted copy)\nfrom B');
});

test('an edit beats a delete, both ways', () => {
  const sync = setup();
  sync(1, { since: 0, changes: [note()] });
  sync(1, { since: 1, changes: [note({ body: 'Edited', baseRev: 1 })] });
  let r = sync(1, { since: 2, changes: [note({ deleted: true, baseRev: 1 })] });
  assert.equal(r.results[0].status, 'kept-server');
  assert.equal(r.notes[0].deleted, false);
  assert.equal(r.notes[0].body, 'Edited');

  sync(1, { since: 2, changes: [note({ body: 'Edited', deleted: true, baseRev: 2 })] }); // rev 3: deleted
  r = sync(1, { since: 3, changes: [note({ body: 'Edited again', baseRev: 2 })] });
  assert.equal(r.results[0].status, 'accepted');
  assert.equal(r.notes[0].deleted, false);
  assert.equal(r.notes[0].body, 'Edited again');
});

test('same body on both sides merges the pin', () => {
  const s = { id: ID, body: 'X', pinned: 0, deleted: 0, created: 1, updated: 10, rev: 5 };
  const d = decide(s, { ...s, pinned: 1, updated: 11, baseRev: 3 });
  assert.equal(d.status, 'merged');
  assert.equal(d.write.pinned, 1);
});

test('conflict copy naming', () => {
  assert.equal(conflictCopy('# Title\nbody'), '# Title (conflicted copy)\nbody');
  assert.equal(conflictCopy(''), 'Conflicted copy\n');
  assert.equal(conflictCopy('| a | b |\n| --- | --- |'), 'Conflicted copy\n| a | b |\n| --- | --- |');
});

test('bad input is rejected', () => {
  const sync = setup();
  assert.throws(() => sync(1, { since: 0, changes: [note({ id: '../x' })] }), /bad note id/);
});

// ---- HTTP ----

async function serve(verify) {
  const db = openDb(':memory:');
  const config = { ...loadConfig({ DEV_LOGIN: '1', PORT: '0' }), googleClientIds: ['web-client'], allowedEmails: ['me@x.com'] };
  const app = createApp(db, config, { verify });
  const server = await new Promise((r) => { const s = app.listen(0, '127.0.0.1', () => r(s)); });
  const base = `http://127.0.0.1:${server.address().port}`;
  return { base, close: () => server.close(), config };
}

test('Google sign-in: allow-list, bearer token, sync, logout', async () => {
  const verify = async (t) => ({ email: t === 'good' ? 'me@x.com' : 'stranger@x.com', sub: t });
  const { base, close } = await serve(verify);
  try {
    const post = (path, body, token) => fetch(base + path, {
      method: 'POST', headers: { 'content-type': 'application/json', ...(token ? { authorization: `Bearer ${token}` } : {}) }, body: JSON.stringify(body),
    });
    assert.equal((await post('/api/auth/google', { idToken: 'bad', client: 'android' })).status, 403);
    const ok = await post('/api/auth/google', { idToken: 'good', client: 'android' });
    assert.equal(ok.status, 200);
    const { token, email } = await ok.json();
    assert.equal(email, 'me@x.com');
    assert.ok(token.length > 30);

    assert.equal((await post('/api/sync', { since: 0, changes: [] })).status, 401);
    const s = await (await post('/api/sync', { since: 0, changes: [note()] }, token)).json();
    assert.equal(s.notes.length, 1);

    assert.equal((await post('/api/auth/logout', {}, token)).status, 200);
    assert.equal((await post('/api/sync', { since: 0, changes: [] }, token)).status, 401);
  } finally { close(); }
});

test('web sessions use a cookie and refuse other origins', async () => {
  const { base, close } = await serve(async () => ({ email: 'me@x.com', sub: '1' }));
  try {
    const r = await fetch(base + '/api/auth/google', { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ idToken: 'x', client: 'web' }) });
    const cookie = r.headers.get('set-cookie');
    assert.match(cookie, /lp_session=.*HttpOnly/i);
    const jar = cookie.split(';')[0];
    const me = await fetch(base + '/api/me', { headers: { cookie: jar } });
    assert.equal((await me.json()).email, 'me@x.com');
    const evil = await fetch(base + '/api/sync', { method: 'POST', headers: { cookie: jar, origin: 'https://evil.example', 'content-type': 'application/json' }, body: '{}' });
    assert.equal(evil.status, 403);
  } finally { close(); }
});
