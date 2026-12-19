import express from 'express';
import { makeAuth, allowed, verifyGoogle, COOKIE } from './auth.js';
import { makeSync } from './sync.js';

/** A tiny fixed-window limiter, per client IP. */
function rateLimit(max, windowMs) {
  const hits = new Map();
  return (req, res, next) => {
    const now = Date.now();
    const key = req.ip;
    let h = hits.get(key);
    if (!h || now - h.start > windowMs) { h = { start: now, n: 0 }; hits.set(key, h); }
    if (++h.n > max) return res.status(429).json({ error: 'Too many attempts. Try again in a few minutes.' });
    if (hits.size > 10_000) for (const [k, v] of hits) if (now - v.start > windowMs) hits.delete(k);
    next();
  };
}

const isLoopback = (ip) => ip === '127.0.0.1' || ip === '::1' || ip === '::ffff:127.0.0.1';

export function createApp(db, config, { verify = (t) => verifyGoogle(config, t) } = {}) {
  const auth = makeAuth(db, config);
  const sync = makeSync(db);
  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 'loopback'); // nginx on the same machine

  app.use((req, res, next) => {
    res.set({
      'X-Content-Type-Options': 'nosniff',
      'Referrer-Policy': 'same-origin',
      'X-Frame-Options': 'DENY',
      'Cross-Origin-Opener-Policy': 'same-origin-allow-popups',
      'Content-Security-Policy': [
        "default-src 'self'",
        "script-src 'self' https://accounts.google.com/gsi/client",
        "style-src 'self' 'unsafe-inline' https://accounts.google.com/gsi/style",
        "frame-src https://accounts.google.com/gsi/",
        "connect-src 'self' https://accounts.google.com/gsi/",
        "img-src 'self' data:",
        "frame-ancestors 'none'",
      ].join('; '),
    });
    next();
  });
  app.use('/api', express.json({ limit: '2mb' }));

  // Cookie sessions only accept writes from our own pages.
  app.use('/api', (req, res, next) => {
    if (req.method === 'GET' || req.get('authorization')) return next();
    const origin = req.get('origin');
    if (origin && config.publicOrigin && origin !== config.publicOrigin) return res.status(403).json({ error: 'Bad origin' });
    if (!origin && req.get('sec-fetch-site') && req.get('sec-fetch-site') !== 'same-origin') return res.status(403).json({ error: 'Bad origin' });
    next();
  });

  const signedIn = (req, res, next) => {
    const s = auth.sessionOf(req);
    if (!s) return res.status(401).json({ error: 'Not signed in' });
    req.session = s;
    next();
  };

  /** Starts a session: a cookie for the web, a token in the body for apps. */
  function start(req, res, user) {
    const kind = req.body?.client === 'android' ? 'android' : 'web';
    const token = auth.createSession(user.id, kind);
    if (kind === 'web') { res.cookie(COOKIE, token, auth.cookieOptions); return res.json({ email: user.email }); }
    return res.json({ email: user.email, token });
  }

  app.get('/api/health', (req, res) => res.json({ ok: true }));
  app.get('/api/config', (req, res) => res.json({ googleClientId: config.googleClientIds[0] ?? null, devLogin: config.devLogin }));

  const limiter = rateLimit(30, 10 * 60_000);
  app.post('/api/auth/google', limiter, async (req, res) => {
    let who;
    try { who = await verify(req.body?.idToken); } catch (e) { return res.status(401).json({ error: 'Google sign-in could not be verified.' }); }
    if (!allowed(config, who.email)) return res.status(403).json({ error: `${who.email} is not allowed to use this Lunapad server.` });
    start(req, res, auth.userFor(who));
  });

  app.post('/api/auth/dev', limiter, (req, res) => {
    if (!config.devLogin || !isLoopback(req.socket.remoteAddress)) return res.status(404).json({ error: 'Not found' });
    const email = String(req.body?.email || 'dev@localhost').toLowerCase();
    start(req, res, auth.userFor({ email, sub: null }));
  });

  app.post('/api/auth/logout', signedIn, (req, res) => {
    auth.endSession(req.session.tokenHash);
    res.clearCookie(COOKIE, { ...auth.cookieOptions, maxAge: undefined });
    res.json({ ok: true });
  });

  app.get('/api/me', signedIn, (req, res) => res.json({ email: req.session.email }));

  app.post('/api/sync', signedIn, (req, res) => {
    try { res.json(sync(req.session.userId, req.body)); } catch (e) { res.status(400).json({ error: e.message }); }
  });

  app.use('/api', (req, res) => res.status(404).json({ error: 'Not found' }));

  app.use(express.static(config.webDir, { index: 'index.html', setHeaders: (res) => res.set('Cache-Control', 'no-cache') }));

  // eslint-disable-next-line no-unused-vars
  app.use((err, req, res, next) => {
    const status = err.status || err.statusCode || 500;
    if (status >= 500) console.error(err);
    res.status(status).json({ error: status >= 500 ? 'Server error' : err.message });
  });

  setInterval(() => auth.expireOld(), 6 * 3600_000).unref();
  return app;
}
