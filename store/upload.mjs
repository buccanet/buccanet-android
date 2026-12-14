// Buccanet's release on Google Play, through the Google Play Developer API version 3
// (https://developers.google.com/android-publisher). `npm run upload` opens an edit of the app, uploads the bundle of
// `npm run pack` unless Play already holds it, with the mapping of R8 from the same build, which Play reads the app's
// crashes and ANRs with, puts the bundle on the track store/listing.json names, the production track, as a full
// rollout with the version's release notes, writes the listing's texts and contact details, replaces the icon, the
// feature graphic and the phone screenshots with those of `npm run render`, and commits the edit. Google reviews the
// release, and with managed publishing off it reaches every user once approved. `npm run upload -- --draft` leaves the
// release as a draft. `npm run upload -- --dry-run` checks the texts and the files and calls nothing. The service account (store/playClient.mjs) needs the permissions on the app
// that store/PLAY.md lists, in the Play Console's Users and permissions.

import { createHash } from 'node:crypto';
import { existsSync } from 'node:fs';
import { readdir, readFile } from 'node:fs/promises';
import path from 'node:path';
import { appVersion, ROOT } from './build.mjs';
import { bundleErrors, imageErrors, mappingErrors } from './images.mjs';
import { listingErrors, playFiles } from './listing.mjs';
import { KEY_FILE, playClient } from './playClient.mjs';

const DRY_RUN = process.argv.includes('--dry-run');
const RELEASE_STATUS = process.argv.includes('--draft') ? 'draft' : 'completed';

// The release's texts and files, read once and checked before any call.
async function readRelease() {
  const { name: version } = appVersion();
  const listing = JSON.parse(await readFile(path.join(ROOT, 'store', 'listing.json'), 'utf8'));
  const release = { version, listing, errors: listingErrors(listing, version) };
  const files = playFiles(ROOT, version);
  const screenshots = listing.screenshots.map((_, index) => files.screenshot(index));
  const paths = [files.bundle, files.mapping, files.icon, files.featureGraphic, ...screenshots];
  const name = (file) => path.relative(ROOT, file);
  const missing = paths.filter((file) => !existsSync(file)).map(name);
  if (missing.length > 0) {
    release.errors.push(`missing ${missing.join(', ')}: npm run pack and npm run render make them`);
    return release;
  }
  const read = await Promise.all(paths.map((file) => readFile(file)));
  const [bundle, mapping, icon, featureGraphic, ...phoneScreenshots] = read;
  release.errors.push(
    ...bundleErrors(name(files.bundle), bundle),
    ...mappingErrors(name(files.mapping), mapping),
    ...imageErrors('icon', name(files.icon), icon),
    ...imageErrors('featureGraphic', name(files.featureGraphic), featureGraphic),
    ...phoneScreenshots.flatMap((bytes, index) => imageErrors('phoneScreenshots', name(screenshots[index]), bytes)),
    ...(await strayScreenshots(files.folder, screenshots.length)),
  );
  return { ...release, bundle, mapping, images: { icon: [icon], featureGraphic: [featureGraphic], phoneScreenshots } };
}

// A screenshot beyond the listing's captions would be left out of the upload, so it counts as an error.
async function strayScreenshots(folder, count) {
  const names = await readdir(folder);
  const stray = names.filter((name) => /^phone-(\d+)\.jpg$/.test(name) && Number(name.match(/\d+/)[0]) > count);
  return stray.map((name) => `${name} has no caption in store/listing.json`);
}

// The bundle goes up in a resumable upload: the first call opens it, the second sends the whole file.
async function uploadBundle(play, edit, bundle) {
  const opened = await fetch(`${play.upload}/edits/${edit}/bundles?uploadType=resumable`, {
    method: 'POST',
    headers: { Authorization: play.authorization, 'X-Upload-Content-Type': 'application/octet-stream' },
  });
  if (!opened.ok) {
    throw new Error(`Google Play refused to open the bundle's upload: ${opened.status} ${await opened.text()}`);
  }
  return play.call('PUT', opened.headers.get('location'), { body: bundle, type: 'application/octet-stream' });
}

// The version code of the bundle: the one Play already holds with the same bytes, which the first release's upload in
// the Play Console leaves (store/PLAY.md), or the one Play gives the bundle this run uploads. `uploaded` says which.
async function bundleVersionCode(play, edit, { version, bundle }) {
  const sha256 = createHash('sha256').update(bundle).digest('hex');
  const { bundles = [] } = await play.call('GET', `${play.app}/edits/${edit}/bundles`);
  const held = bundles.find((entry) => entry.sha256 === sha256);
  if (held) {
    console.log(`Google Play already holds the bundle of ${version} as version code ${held.versionCode}`);
    return { versionCode: held.versionCode, uploaded: false };
  }
  const { versionCode } = await uploadBundle(play, edit, bundle);
  console.log(`Uploaded the bundle of ${version} as version code ${versionCode}`);
  return { versionCode, uploaded: true };
}

// The mapping of R8 for the bundle's version code. Play takes it only in the edit that adds the bundle: once a bundle
// is in, it answers FAILED_PRECONDITION to a mapping for its version code.
async function uploadMapping(play, edit, versionCode, mapping) {
  const url = `${play.upload}/edits/${edit}/apks/${versionCode}/deobfuscationFiles/proguard?uploadType=media`;
  await play.call('POST', url, { body: mapping, type: 'application/octet-stream' });
  console.log(`Uploaded the mapping of R8 for version code ${versionCode}`);
}

async function writeListing(play, edit, listing) {
  const { defaultLanguage: language } = listing;
  await play.call('PUT', `${play.app}/edits/${edit}/details`, {
    json: { defaultLanguage: language, contactEmail: listing.contactEmail, contactWebsite: listing.website },
  });
  await play.call('PUT', `${play.app}/edits/${edit}/listings/${language}`, {
    json: {
      language, title: listing.title, shortDescription: listing.shortDescription,
      fullDescription: listing.fullDescription,
    },
  });
}

async function writeImages(play, edit, language, images) {
  for (const [imageType, files] of Object.entries(images)) {
    const listingImages = `/edits/${edit}/listings/${language}/${imageType}`;
    await play.call('DELETE', `${play.app}${listingImages}`);
    for (const bytes of files) {
      const type = imageType === 'icon' ? 'image/png' : 'image/jpeg';
      await play.call('POST', `${play.upload}${listingImages}?uploadType=media`, { body: bytes, type });
    }
  }
}

async function release(play, edit, { version, listing, bundle, mapping, images }) {
  const { versionCode, uploaded } = await bundleVersionCode(play, edit, { version, bundle });
  if (uploaded) {
    await uploadMapping(play, edit, versionCode, mapping);
  }
  await play.call('PUT', `${play.app}/edits/${edit}/tracks/${listing.track}`, {
    json: {
      track: listing.track,
      releases: [{
        name: version, versionCodes: [String(versionCode)], status: RELEASE_STATUS,
        releaseNotes: [{ language: listing.defaultLanguage, text: listing.releaseNotes[version] }],
      }],
    },
  });
  await writeListing(play, edit, listing);
  await writeImages(play, edit, listing.defaultLanguage, images);
}

// One edit carries the whole release: it is committed once every part is in, and deleted when a part fails.
async function upload(checked) {
  const play = await playClient(checked.listing.packageName);
  const { id: edit } = await play.call('POST', `${play.app}/edits`);
  try {
    await release(play, edit, checked);
    await play.call('POST', `${play.app}/edits/${edit}:validate`);
    await play.call('POST', `${play.app}/edits/${edit}:commit`);
  } catch (error) {
    await play.call('DELETE', `${play.app}/edits/${edit}`).catch(() => undefined);
    throw error;
  }
  console.log(`Buccanet ${checked.version} is on the ${checked.listing.track} track (${RELEASE_STATUS})`);
}

function printDryRun({ version, listing, errors }) {
  const length = (text) => [...(text ?? '')].length;
  const lengths = [
    `title ${length(listing.title)}`,
    `short description ${length(listing.shortDescription)}`,
    `full description ${length(listing.fullDescription)}`,
    `release notes ${length(listing.releaseNotes?.[version])}`,
  ];
  console.log(`Buccanet ${version} for ${listing.packageName}, track ${listing.track}, ${RELEASE_STATUS}`);
  console.log(`Characters: ${lengths.join(', ')}`);
  console.log(`${listing.screenshots.length} phone screenshots`);
  const key = existsSync(KEY_FILE) ? `Service account key at ${KEY_FILE}` : `No service account key at ${KEY_FILE} yet`;
  console.log(key);
  const listed = errors.map((error, index) => `${index + 1}. ${error}`).join('\n');
  console.log(errors.length === 0 ? 'Ready to upload' : `Not ready:\n${listed}`);
}

const checked = await readRelease();
if (DRY_RUN) {
  printDryRun(checked);
  process.exitCode = checked.errors.length === 0 ? 0 : 1;
} else if (checked.errors.length > 0) {
  throw new Error(`The release is not ready:\n${checked.errors.join('\n')}`);
} else {
  await upload(checked);
}
