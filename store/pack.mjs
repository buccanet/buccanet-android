// Packs Buccanet for Google Play (`npm run pack`): the core of vendor/buccanet, then the release bundle Gradle signs
// with the upload key, copied to store/build/play/buccanet-<version>.aab with the mapping of R8 that shrank it beside
// it (buccanet-<version>-mapping.txt), which `npm run upload` sends together. Google Play re-signs what it ships with
// the app signing key it holds (Play App Signing).
//
// The upload key's keystore and passwords come from ~/.config/buccanet-android/.env, read into the environment of the
// Gradle run alone; this script prints none of them.

import { createHash } from 'node:crypto';
import { existsSync } from 'node:fs';
import { copyFile, mkdir, readdir, readFile, rm } from 'node:fs/promises';
import { homedir } from 'node:os';
import path from 'node:path';
import { appVersion, buildCore, gradle, ROOT } from './build.mjs';
import { playFiles } from './listing.mjs';

const UPLOAD_KEY_ENV = path.join(homedir(), '.config', 'buccanet-android', '.env');
const UPLOAD_KEY_VARIABLES = [
  'BUCCANET_UPLOAD_KEYSTORE', 'BUCCANET_UPLOAD_KEYSTORE_PASSWORD', 'BUCCANET_UPLOAD_KEY_ALIAS',
  'BUCCANET_UPLOAD_KEY_PASSWORD',
];
const OUTPUTS = path.join(ROOT, 'app', 'build', 'outputs');
const GRADLE_BUNDLE = path.join(OUTPUTS, 'bundle', 'release', 'app-release.aab');
const GRADLE_MAPPING = path.join(OUTPUTS, 'mapping', 'release', 'mapping.txt');

// A run without the upload key would build an unsigned bundle, which Play refuses.
function uploadKeyEnv() {
  if (existsSync(UPLOAD_KEY_ENV)) {
    process.loadEnvFile(UPLOAD_KEY_ENV);
  }
  const missing = UPLOAD_KEY_VARIABLES.filter((name) => !process.env[name]);
  if (missing.length > 0) {
    throw new Error(`The upload key needs ${missing.join(', ')}, which ${UPLOAD_KEY_ENV} holds on the operator's Mac`);
  }
  return process.env;
}

// Only this version's bundle and mapping stay in the folder.
async function removeOlderReleases(folder, keep) {
  const kept = keep.map((file) => path.basename(file));
  const names = await readdir(folder);
  const older = names.filter((name) => /^buccanet-[\d.]+(\.aab|-mapping\.txt)$/.test(name) && !kept.includes(name));
  await Promise.all(older.map((name) => rm(path.join(folder, name))));
}

const env = uploadKeyEnv();
const { name: version } = appVersion();
const files = playFiles(ROOT, version);
buildCore();
gradle([':app:bundleRelease'], { env });
await mkdir(files.folder, { recursive: true });
await copyFile(GRADLE_BUNDLE, files.bundle);
await copyFile(GRADLE_MAPPING, files.mapping);
await removeOlderReleases(files.folder, [files.bundle, files.mapping]);
const sha256 = createHash('sha256').update(await readFile(files.bundle)).digest('hex');
console.log(`Buccanet ${version} for Google Play in ${path.relative(ROOT, files.bundle)}, SHA-256 ${sha256}`);
