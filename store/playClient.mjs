// The Google Play Developer API version 3 (https://developers.google.com/android-publisher) for store/upload.mjs: an
// access token the service account signs for itself, and calls to the app's endpoints with it.
//
// The service account's JSON key is ~/.config/google-play/service-account.json, or the file
// GOOGLE_PLAY_SERVICE_ACCOUNT names. store/PLAY.md lists the permissions it needs in the Play Console's
// Users and permissions. The token request is signed here, and no part of the key is printed.

import { createSign } from 'node:crypto';
import { existsSync } from 'node:fs';
import { readFile } from 'node:fs/promises';
import { homedir } from 'node:os';
import path from 'node:path';

const API = 'https://androidpublisher.googleapis.com/androidpublisher/v3/applications';
const UPLOAD_API = 'https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications';
const SCOPE = 'https://www.googleapis.com/auth/androidpublisher';
const TOKEN_SECONDS = 3600;
export const KEY_FILE = process.env.GOOGLE_PLAY_SERVICE_ACCOUNT
  ?? path.join(homedir(), '.config', 'google-play', 'service-account.json');

const base64Url = (data) => Buffer.from(data).toString('base64url');

// An OAuth access token for the service account, from a JWT it signs with its own key.
async function accessToken() {
  if (!existsSync(KEY_FILE)) {
    throw new Error(`No service account key at ${KEY_FILE}: store/PLAY.md tells how the owner creates it`);
  }
  const account = JSON.parse(await readFile(KEY_FILE, 'utf8'));
  const now = Math.floor(Date.now() / 1000);
  const header = base64Url(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const claims = base64Url(JSON.stringify({
    iss: account.client_email, scope: SCOPE, aud: account.token_uri, iat: now, exp: now + TOKEN_SECONDS,
  }));
  const signature = createSign('RSA-SHA256').update(`${header}.${claims}`).sign(account.private_key, 'base64url');
  const response = await fetch(account.token_uri, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${header}.${claims}.${signature}`,
    }),
  });
  if (!response.ok) {
    throw new Error(`Google refused the service account's token request: ${response.status} ${await response.text()}`);
  }
  return (await response.json()).access_token;
}

// A client of the app's endpoints. `call` throws on any answer other than 2xx, with Google's own message, and its
// error carries the HTTP status, so a caller can tell a missing resource (404) from a refusal.
export async function playClient(packageName) {
  const authorization = `Bearer ${await accessToken()}`;
  const call = async (method, url, { json, body, type } = {}) => {
    const headers = { Authorization: authorization };
    if (json !== undefined || type) {
      headers['Content-Type'] = type ?? 'application/json';
    }
    const response = await fetch(url, { method, headers, body: json !== undefined ? JSON.stringify(json) : body });
    const text = await response.text();
    if (!response.ok) {
      const error = new Error(`Google Play answered ${response.status} to ${method} ${url}: ${text}`);
      error.status = response.status;
      throw error;
    }
    return text ? JSON.parse(text) : {};
  };
  return { call, authorization, app: `${API}/${packageName}`, upload: `${UPLOAD_API}/${packageName}` };
}
