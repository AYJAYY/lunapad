import { fileURLToPath } from 'node:url';
import path from 'node:path';

const list = (v) => String(v ?? '').split(',').map((s) => s.trim()).filter(Boolean);

/** Reads settings from the environment (the systemd unit loads /etc/lunapad/lunapad.env). */
export function loadConfig(env = process.env) {
  const production = env.NODE_ENV === 'production';
  const config = {
    production,
    port: Number(env.PORT || 8787),
    host: env.HOST || '127.0.0.1',
    dbPath: env.DB_PATH || path.resolve('lunapad.db'),
    // The first id is the web client; any others (e.g. none for now) are also accepted as token audiences.
    googleClientIds: list(env.GOOGLE_CLIENT_ID),
    allowedEmails: list(env.ALLOWED_EMAILS).map((e) => e.toLowerCase()),
    publicOrigin: env.PUBLIC_ORIGIN || (production ? '' : `http://localhost:${env.PORT || 8787}`),
    cookieSecure: env.COOKIE_SECURE ? env.COOKIE_SECURE !== '0' : production,
    // Test-only sign-in without Google. Never available in production, and only from this machine.
    devLogin: !production && env.DEV_LOGIN === '1',
    webDir: path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../web'),
  };
  if (production) {
    if (!config.googleClientIds.length) throw new Error('GOOGLE_CLIENT_ID is not set');
    if (!config.allowedEmails.length) throw new Error('ALLOWED_EMAILS is not set');
    if (!config.publicOrigin) throw new Error('PUBLIC_ORIGIN is not set');
  }
  return config;
}
