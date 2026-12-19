// Writes a consistent copy of the database to <dir>/lunapad-YYYY-MM-DD.db and keeps the newest <keep>.
//   node scripts/backup.js /var/lib/lunapad/backups 14
import Database from 'better-sqlite3';
import { mkdirSync, readdirSync, rmSync } from 'node:fs';
import path from 'node:path';

const [dir = 'backups', keep = '14'] = process.argv.slice(2);
const src = process.env.DB_PATH || 'lunapad.db';
mkdirSync(dir, { recursive: true });
const out = path.join(dir, `lunapad-${new Date().toISOString().slice(0, 10)}.db`);
const db = new Database(src, { readonly: true, fileMustExist: true });
await db.backup(out);
db.close();
const old = readdirSync(dir).filter((f) => /^lunapad-\d{4}-\d\d-\d\d\.db$/.test(f)).sort().reverse().slice(Number(keep));
for (const f of old) rmSync(path.join(dir, f));
console.log(`Backed up to ${out}${old.length ? `, removed ${old.length} old` : ''}`);
