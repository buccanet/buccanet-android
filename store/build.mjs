// The builds the Google Play scripts share: the Rust core and its Kotlin bindings (build-core.sh), Gradle tasks of the
// app, and the version the app's Gradle build names. Gradle runs with the JDK and the Android SDK of the environment
// (JAVA_HOME and ANDROID_HOME).

import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import path from 'node:path';

export const ROOT = path.resolve(import.meta.dirname, '..');
export const PACKAGE = 'chat.buccanet.android';

// versionName and versionCode as app/build.gradle.kts sets them in defaultConfig.
export function appVersion(root = ROOT) {
  const gradle = readFileSync(path.join(root, 'app', 'build.gradle.kts'), 'utf8');
  const name = gradle.match(/versionName = "([^"]+)"/)?.[1];
  const code = gradle.match(/versionCode = (\d+)/)?.[1];
  if (!name || !code) {
    throw new Error('app/build.gradle.kts names no versionName or versionCode');
  }
  return { name, code: Number(code) };
}

// The core from vendor/buccanet, so the bundle carries the library and bindings of the pinned core commit.
export function buildCore(root = ROOT) {
  execFileSync(path.join(root, 'build-core.sh'), { cwd: root, stdio: 'inherit' });
}

export function gradle(tasks, { root = ROOT, env = process.env, properties = {} } = {}) {
  const flags = Object.entries(properties).map(([name, value]) => `-P${name}=${value}`);
  execFileSync('./gradlew', [...flags, ...tasks], { cwd: root, stdio: 'inherit', env });
}
