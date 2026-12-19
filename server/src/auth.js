import { createHash, randomBytes } from 'node:crypto';
import { createRemoteJWKSet, jwtVerify } from 'jose';

const GOOGLE_KEYS = createRemoteJWKSet(new URL('https://www.googleapis.com/oauth2/v3/certs'));
export const COOKIE = 'lp_session';
const SESSION_DAYS = 180;

export const hashToken = (t) => createHash('sha256').update(t).digest('hex');

/** True when [email] may sign in. */
export function allowed(config, email) {
  return config.allowedEmails.includes(String(email).trim().toLowerCase());
}

/** Checks a Google ID token and returns { email, sub }. Throws on anything off. */
export async function verifyGoogle(config, idToken, verify = jwtVerify) {
  const { payload } = await verify(String(idToken), GOOGLE_KEYS, {
    issuer: ['https://accounts.google.com', 'accounts.google.com'],
    audience: config.googleClientIds,
  });
  if (!payload.email || payload.email_verified !== true) throw new Error('Google account email is not verified');
  return { email: String(payload.email).toLowerCase(), sub: String(payload.sub) };
}

export function makeAuth(db, config) {
  const findBySub = db.prepare('SELECT * FROM users WHERE google_sub = ?');
  const findByEmail = db.prepare('SELECT * FROM users WHERE email = ?');
  const insertUser = db.prepare('INSERT INTO users (email, google_sub, created) VALUES (?, ?, ?)');
  const setSub = db.prepare('UPDATE users SET google_sub = ? WHERE id = ?');
  const insertSession = db.prepare('INSERT INTO sessions (token_hash, user_id, kind, created, last_used) VALUES (?, ?, ?, ?, ?)');
  const getSession = db.prepare('SELECT s.*, u.email FROM sessions s JOIN users u ON u.id = s.user_id WHERE token_hash = ?');
  const touch = db.prepare('UPDATE sessions SET last_used = ? WHERE token_hash = ?');
  const remove = db.prepare('DELETE FROM sessions WHERE token_hash = ?');
  const expire = db.prepare('DELETE FROM sessions WHERE last_used < ?');

  /** Finds or creates the user for a verified identity. */
  function userFor({ email, sub }) {
    let u = (sub && findBySub.get(sub)) || findByEmail.get(email);
    if (!u) { insertUser.run(email, sub ?? null, Date.now()); u = findByEmail.get(email); }
    else if (sub && !u.google_sub) setSub.run(sub, u.id);
    return u;
  }

  function createSession(userId, kind) {
    const token = randomBytes(32).toString('base64url');
    const now = Date.now();
    insertSession.run(hashToken(token), userId, kind, now, now);
    return token;
  }

  /** The session for a request: a Bearer token (Android) or the cookie (web). */
  function sessionOf(req) {
    const h = req.get('authorization') || '';
    const bearer = h.startsWith('Bearer ') ? h.slice(7).trim() : null;
    const token = bearer || readCookie(req, COOKIE);
    if (!token) return null;
    const s = getSession.get(hashToken(token));
    if (!s) return null;
    const now = Date.now();
    if (now - s.last_used > SESSION_DAYS * 864e5) { remove.run(s.token_hash); return null; }
    if (now - s.last_used > 60_000) touch.run(now, s.token_hash);
    return { userId: s.user_id, email: s.email, tokenHash: s.token_hash, viaCookie: !bearer };
  }

  return {
    userFor, createSession, sessionOf,
    endSession: (tokenHash) => remove.run(tokenHash),
    expireOld: () => expire.run(Date.now() - SESSION_DAYS * 864e5),
    cookieOptions: { httpOnly: true, secure: config.cookieSecure, sameSite: 'lax', path: '/', maxAge: SESSION_DAYS * 864e5 },
  };
}

export function readCookie(req, name) {
  const raw = req.get('cookie');
  if (!raw) return null;
  for (const part of raw.split(';')) {
    const i = part.indexOf('=');
    if (i > 0 && part.slice(0, i).trim() === name) return decodeURIComponent(part.slice(i + 1).trim());
  }
  return null;
}
