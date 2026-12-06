// Renders the images of Buccanet's Google Play listing into store/build/play (`npm run render`): the screens of the
// app from the emulator ANDROID_SERIAL names (store/capture.mjs), then the phone screenshots, the feature graphic and
// the 512 pixel icon around them (store/frames.mjs). `npm run render -- --frames-only` draws the images again from
// the screens already in store/build/play/captures, with no emulator.

import { mkdir, readFile } from 'node:fs/promises';
import path from 'node:path';
import { appVersion, ROOT } from './build.mjs';
import { captureScreens } from './capture.mjs';
import { drawListingImages } from './frames.mjs';
import { playFiles } from './listing.mjs';

const files = playFiles(ROOT, appVersion().name);
const listing = JSON.parse(await readFile(path.join(ROOT, 'store', 'listing.json'), 'utf8'));
await mkdir(files.folder, { recursive: true });
if (!process.argv.includes('--frames-only')) {
  await captureScreens(files.captures);
}
await drawListingImages(listing, files);
console.log(`Google Play images in ${path.relative(ROOT, files.folder)}`);
