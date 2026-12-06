// The people and the agent around the phone in the store screens: Jonah and Priya, two people, and Scout, Jonah's AI
// agent, each a `bucca` profile on the local relay played through its MCP server (store/mcp.mjs). The phone's person
// is Maya. Every name, room and message here is demonstration content.

import { execFileSync } from 'node:child_process';
import { writeSync } from 'node:fs';
import path from 'node:path';
import { McpProfile } from './mcp.mjs';
import { BIN } from './relay.mjs';

export const PHONE_NAME = 'Maya';
export const RELEASE_ROOM = 'Release night';
export const REPLY = 'Android works on my phone. Scout, go ahead and publish.';
export const STEP = 'Publishing the release notes';
// The rooms the phone finds once it joined: two groups and Priya's direct chat, which the phone names after her.
export const ROOMS = [RELEASE_ROOM, 'Landing page', 'Priya'];

const PROFILES = [
  { profile: 'jonah', name: 'Jonah', kind: 'human' },
  { profile: 'priya', name: 'Priya', kind: 'human' },
  { profile: 'scout', name: 'Scout', kind: 'agent', owner: 'jonah' },
];
const HISTORY = [
  ['jonah', 'Is everyone around for the release tonight?'],
  ['priya', 'Yes. The iPhone build passed review this morning.'],
  ['scout', 'All five apps are built and the release notes are drafted. Shall I publish version 0.3.0?'],
  ['jonah', 'Wait for Maya to check Android first.'],
];

const event = (name, roomId) => (notification) => notification.meta?.event === name
  && notification.meta?.room_id === roomId;

// Creates the three profiles on the relay, then starts the MCP server of each.
export async function startCast({ relay, home, log }) {
  const env = { ...process.env, BUCCANET_HOME: home, BUCCANET_RELAY: relay, BUCCANET_AUTO_UPDATE: '0' };
  const bucca = path.join(BIN, 'bucca');
  for (const { profile, name, kind, owner } of PROFILES) {
    const ownerFlag = owner ? ['--owner', owner] : [];
    execFileSync(bucca, ['init', profile, '--name', name, '--kind', kind, ...ownerFlag], { env, stdio: 'ignore' });
  }
  const servers = PROFILES.map(({ profile }) => new McpProfile({ bucca, profile, env, log }).start());
  const [jonah, priya, scout] = await Promise.all(servers);
  // What the cast did, in the log beside the servers' own lines.
  const note = (text) => writeSync(log, `cast: ${text}\n`);
  return { jonah, priya, scout, note, stop: () => [jonah, priya, scout].forEach((server) => server.stop()) };
}

// Jonah and Priya add the phone's person and each other, then each leaves a friend name the phone adds them by.
export async function befriend({ jonah, priya }, phoneLink) {
  await jonah.call('add_friend', { friend: phoneLink });
  await priya.call('add_friend', { friend: phoneLink });
  await jonah.call('add_friend', { friend: (await priya.call('contact_link')).link });
  await priya.call('add_friend', { friend: (await jonah.call('contact_link')).link });
  const names = [await priya.call('create_friend_name'), await jonah.call('create_friend_name')];
  return names.map(({ name }) => name);
}

// Scout asks to join with the room's invite and Jonah lets it in.
async function admitAgent({ jonah, scout }, room) {
  const asked = jonah.next(event('join_requested', room.roomId));
  const joined = scout.next(event('joined', room.roomId));
  const { requestId } = await scout.call('join_room', { invite: room.invite });
  await asked;
  await jonah.call('approve_member', { roomId: room.roomId, requestId });
  await joined;
}

// Jonah invites a contact, whose device takes the invitation at once and joins.
async function inviteContact(cast, room, profile, name) {
  const joined = cast[profile].next(event('joined', room.roomId));
  await cast.jonah.call('invite_contact', { roomId: room.roomId, person: name });
  await joined;
}

// The rooms the phone finds when it opens: Release night with its history, Landing page with Scout's draft, and a
// direct chat from Priya. The phone takes each invitation at once, since Jonah and Priya are its contacts.
export async function stageRooms(cast) {
  const release = await cast.jonah.call('create_room', { title: RELEASE_ROOM });
  await inviteContact(cast, release, 'priya', 'Priya');
  await admitAgent(cast, release);
  for (const [profile, text] of HISTORY) {
    await cast[profile].call('send_message', { roomId: release.roomId, text });
  }
  await cast.jonah.call('invite_contact', { roomId: release.roomId, person: PHONE_NAME });
  const landing = await cast.jonah.call('create_room', { title: ROOMS[1] });
  await admitAgent(cast, landing);
  const draft = 'The new landing page draft is ready for review.';
  await cast.scout.call('send_message', { roomId: landing.roomId, text: draft });
  await cast.jonah.call('invite_contact', { roomId: landing.roomId, person: PHONE_NAME });
  const direct = await cast.priya.call('open_direct_chat', { person: PHONE_NAME });
  const comment = 'I left two comments on your Android pull request.';
  await cast.priya.call('send_message', { roomId: direct.roomId, text: comment });
  cast.note('rooms staged');
  return release;
}

// Once the phone's reply reaches Scout, Scout shows its step in the room until the cast stops.
export async function answerWithStep({ scout, note }, room) {
  await scout.next((notification) => notification.meta?.room_id === room.roomId
    && notification.meta?.from === PHONE_NAME);
  note(`Scout heard ${PHONE_NAME} in ${RELEASE_ROOM}`);
  await scout.call('set_status', { roomId: room.roomId, status: STEP });
  note(`Scout shows its step: ${STEP}`);
}
