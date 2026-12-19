import Database from 'better-sqlite3';

/** Opens (and if needed creates) the database. Use ':memory:' for tests. */
export function openDb(path) {
  const db = new Database(path);
  db.pragma('journal_mode = WAL');
  db.pragma('foreign_keys = ON');
  db.exec(`
    CREATE TABLE IF NOT EXISTS users (
      id         INTEGER PRIMARY KEY,
      email      TEXT NOT NULL UNIQUE,
      google_sub TEXT UNIQUE,
      rev        INTEGER NOT NULL DEFAULT 0,
      created    INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS notes (
      user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      id      TEXT NOT NULL,
      body    TEXT NOT NULL,
      pinned  INTEGER NOT NULL DEFAULT 0,
      deleted INTEGER NOT NULL DEFAULT 0,
      created INTEGER NOT NULL,
      updated INTEGER NOT NULL,
      rev     INTEGER NOT NULL,
      PRIMARY KEY (user_id, id)
    );
    CREATE INDEX IF NOT EXISTS notes_rev ON notes(user_id, rev);
    CREATE TABLE IF NOT EXISTS sessions (
      token_hash TEXT PRIMARY KEY,
      user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      kind       TEXT NOT NULL,
      created    INTEGER NOT NULL,
      last_used  INTEGER NOT NULL
    );
  `);
  return db;
}
