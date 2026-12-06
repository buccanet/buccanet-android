// The screens of the Google Play listing, from the app on the emulator ANDROID_SERIAL names, so no other device is
// touched. The script builds the storeScreens build (the release build pointed at a local relay, signed with the
// debug key, see app/build.gradle.kts) and its instrumentation, starts a local relay (store/relay.mjs), and runs the
// phases of StoreScreensTest with the cast (store/cast.mjs) acting between them: the phone creates its device, adds
// Priya and Jonah by their friend names, joins the rooms they invite it to, then starts again, opens Release night,
// answers, and waits for Scout's step. The
// status bar shows 10:00 in the system's demo mode. The screens land in store/build/play/captures.

import { execFile, execFileSync } from 'node:child_process';
import { openSync } from 'node:fs';
import { mkdir, rm } from 'node:fs/promises';
import path from 'node:path';
import { promisify } from 'node:util';
import { buildCore, gradle, PACKAGE, ROOT } from './build.mjs';
import {
  answerWithStep, befriend, PHONE_NAME, RELEASE_ROOM, REPLY, ROOMS, STEP, stageRooms, startCast,
} from './cast.mjs';
import { startRelay } from './relay.mjs';

const RELAY_PORT = Number(process.env.BUCCANET_STORE_RELAY_PORT ?? 8766);
const APKS = path.join(ROOT, 'app', 'build', 'outputs', 'apk');
const SCREENS_BUILD = [
  path.join(APKS, 'storeScreens', 'app-storeScreens.apk'),
  path.join(APKS, 'androidTest', 'storeScreens', 'app-storeScreens-androidTest.apk'),
];
const TEST = `${PACKAGE}.StoreScreensTest`;
const RUNNER = `${PACKAGE}.test/androidx.test.runner.AndroidJUnitRunner`;
const DEVICE_SHOTS = '/data/local/tmp/buccanet-store';
// The status bar of every screen: 10:00, a full battery, a full Wi-Fi signal, no mobile signal and no notification
// icon.
const DEMO_COMMANDS = [
  ['enter'],
  ['clock', '-e', 'hhmm', '1000'],
  ['battery', '-e', 'level', '100', '-e', 'plugged', 'false'],
  ['network', '-e', 'wifi', 'show', '-e', 'level', '4', '-e', 'fully', 'true'],
  ['network', '-e', 'mobile', 'hide'],
  ['notifications', '-e', 'visible', 'false'],
];

// The emulator the caller named, reached with the SDK's adb; never the first device adb would pick.
function deviceAdb() {
  const serial = process.env.ANDROID_SERIAL;
  const sdk = process.env.ANDROID_HOME;
  if (!serial || !sdk) {
    throw new Error('Set ANDROID_SERIAL to the emulator for the screens and ANDROID_HOME to the Android SDK');
  }
  const binary = path.join(sdk, 'platform-tools', 'adb');
  const adb = (args) => execFileSync(binary, ['-s', serial, ...args], { encoding: 'utf8' });
  adb.async = (args) => promisify(execFile)(binary, ['-s', serial, ...args], { encoding: 'utf8' });
  return adb;
}

// Messages from the cast would raise heads up notifications over the screens, a keyboard would cover the composer,
// and the demo mode fixes the status bar. Returns what puts the device back: the keyboards it had and its settings.
function quietDevice(adb) {
  const keyboards = adb(['shell', 'ime', 'list', '-s']).split('\n').map((line) => line.trim()).filter(Boolean);
  keyboards.forEach((keyboard) => adb(['shell', 'ime', 'disable', keyboard]));
  adb(['shell', 'settings', 'put', 'global', 'heads_up_notifications_enabled', '0']);
  adb(['shell', 'settings', 'put', 'global', 'sysui_demo_allowed', '1']);
  DEMO_COMMANDS.forEach((command) => demo(adb, command));
  return () => {
    demo(adb, ['exit']);
    adb(['shell', 'settings', 'put', 'global', 'sysui_demo_allowed', '0']);
    adb(['shell', 'settings', 'put', 'global', 'heads_up_notifications_enabled', '1']);
    keyboards.forEach((keyboard) => adb(['shell', 'ime', 'enable', keyboard]));
    if (keyboards.length > 0) {
      adb(['shell', 'ime', 'set', keyboards[0]]);
    }
  };
}

const demo = (adb, [command, ...extras]) =>
  adb(['shell', 'am', 'broadcast', '-a', 'com.android.systemui.demo', '-e', 'command', command, ...extras]);

// The app starts from nothing. A copy signed with another key, such as the upload key's release, goes first, since
// Android refuses to update an app across signing keys.
function installScreensBuild(adb) {
  const installed = adb(['shell', 'pm', 'list', 'packages', PACKAGE]).split('\n').map((line) => line.trim())
    .includes(`package:${PACKAGE}`);
  if (installed) {
    adb(['uninstall', PACKAGE]);
  }
  SCREENS_BUILD.forEach((apk) => adb(['install', '-r', apk]));
  adb(['shell', 'pm', 'grant', PACKAGE, 'android.permission.POST_NOTIFICATIONS']);
  adb(['logcat', '-c']);
}

// The device's shell splits the command line adb hands it, so each value travels in single quotes.
const quoted = (value) => `'${String(value).replaceAll("'", "'\\''")}'`;

async function instrument(adb, phase, args) {
  const extras = Object.entries(args).flatMap(([name, value]) => ['-e', name, quoted(value)]);
  const command = ['shell', 'am', 'instrument', '-w', ...extras, '-e', 'class', `${TEST}#${phase}`, RUNNER];
  const { stdout } = await adb.async(command);
  if (!stdout.includes('OK (1 test)')) {
    throw new Error(`StoreScreensTest#${phase} failed:\n${stdout}`);
  }
}

// A value a phase logged under the tag buccanet-test, read once the phase has ended.
function reported(adb, key) {
  const lines = adb(['logcat', '-d', '-s', 'buccanet-test:I']).split('\n');
  const line = lines.findLast((entry) => entry.includes(` ${key} `));
  if (!line) {
    throw new Error(`StoreScreensTest logged no ${key}`);
  }
  return line.slice(line.indexOf(` ${key} `) + key.length + 2).trim();
}

async function playPhases(adb, { relay, stage, log }) {
  await instrument(adb, 'onboard', { name: PHONE_NAME });
  const cast = await startCast({ relay: relay.url, home: stage, log });
  try {
    const friends = await befriend(cast, reported(adb, 'CONTACT_LINK'));
    await instrument(adb, 'addFriends', { friends: friends.join(',') });
    const room = await stageRooms(cast);
    await instrument(adb, 'joinRooms', { joined: ROOMS.join(',') });
    const stepShown = answerWithStep(cast, room);
    await instrument(adb, 'screens', { room: RELEASE_ROOM, reply: REPLY, step: STEP });
    await stepShown;
  } finally {
    cast.stop();
  }
}

export async function captureScreens(captures) {
  const adb = deviceAdb();
  buildCore();
  const properties = { 'buccanet.relay': `http://10.0.2.2:${RELAY_PORT}`, 'buccanet.testBuildType': 'storeScreens' };
  gradle([':app:assembleStoreScreens', ':app:assembleStoreScreensAndroidTest'], { properties });
  // The profiles' sockets live in their folders, whose paths stay within the 104 bytes a socket path may hold.
  const stage = path.join(path.dirname(path.dirname(captures)), 'cast');
  await rm(stage, { recursive: true, force: true });
  await mkdir(stage, { recursive: true });
  const log = openSync(path.join(stage, 'cast.log'), 'a');
  const relay = await startRelay({ port: RELAY_PORT, log });
  installScreensBuild(adb);
  const restore = quietDevice(adb);
  try {
    await playPhases(adb, { relay, stage, log });
  } finally {
    restore();
    relay.stop();
  }
  await rm(captures, { recursive: true, force: true });
  await mkdir(captures, { recursive: true });
  adb(['pull', `${DEVICE_SHOTS}/.`, captures]);
}
