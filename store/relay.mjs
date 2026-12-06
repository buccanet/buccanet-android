// A local Buccanet relay for the store screens, on a fresh MongoDB database that stop() drops. The relay and the
// `bucca` command come from the Cargo build folder the seven repositories share beside this one
// (../.cargo-target/release, see ../.cargo/config.toml); BUCCANET_BIN names another folder.

import { execFileSync, spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import path from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import { ROOT } from './build.mjs';

export const BIN = process.env.BUCCANET_BIN ?? path.resolve(ROOT, '..', '.cargo-target', 'release');
const MONGODB_URI = 'mongodb://127.0.0.1:27017';
const START_SECONDS = 30;

// Waits for the relay's health check, the one wait on a server starting.
async function listening(url) {
  for (let second = 0; second < START_SECONDS; second += 1) {
    const healthy = await fetch(`${url}/healthz`).then((response) => response.ok, () => false);
    if (healthy) {
      return;
    }
    await delay(1000);
  }
  throw new Error(`The relay did not answer on ${url} within ${START_SECONDS} seconds`);
}

// Starts the relay on `port`. The emulator reaches it through 10.0.2.2, the origin its links carry.
export async function startRelay({ port, log }) {
  const database = `buccanet_store_${randomBytes(4).toString('hex')}`;
  const env = {
    ...process.env, PORT: String(port), MONGODB_URI, MONGODB_DB: database, MESSAGE_TTL_DAYS: '30',
    PUBLIC_ORIGIN: `http://10.0.2.2:${port}`, RELAY_KEYS_SECRET: randomBytes(32).toString('base64url'),
  };
  const relay = spawn(path.join(BIN, 'buccanet-relay'), { env, stdio: ['ignore', log, log] });
  const url = `http://127.0.0.1:${port}`;
  await listening(url);
  const stop = () => {
    relay.kill();
    execFileSync('mongosh', ['--quiet', `${MONGODB_URI}/${database}`, '--eval', 'db.dropDatabase()']);
  };
  return { url, stop };
}
