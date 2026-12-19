import { loadConfig } from './config.js';
import { openDb } from './db.js';
import { createApp } from './app.js';

const config = loadConfig();
const db = openDb(config.dbPath);
const app = createApp(db, config);

const server = app.listen(config.port, config.host, () => {
  console.log(`Lunapad server on http://${config.host}:${config.port} (db ${config.dbPath})`);
  if (config.devLogin) console.log('DEV_LOGIN is on: anyone on this machine can sign in without Google.');
});

for (const sig of ['SIGINT', 'SIGTERM']) process.on(sig, () => { server.close(); db.close(); process.exit(0); });
