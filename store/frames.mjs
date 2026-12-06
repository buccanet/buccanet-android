// Draws the images of the Google Play listing from store/play.html in Chromium: each phone screenshot with its
// caption around a screen of store/build/play/captures, the feature graphic with the Buccanet lockup, and the 512
// pixel icon from the core's master icon, the full square tile, since Play draws its own rounded mask over it. The
// screenshots and the feature graphic are JPEGs, which have no alpha channel, as Play asks of them.

import { readdir, readFile, rm } from 'node:fs/promises';
import { createRequire } from 'node:module';
import path from 'node:path';
import { chromium } from 'playwright';
import { ROOT } from './build.mjs';

const LOGO = path.join(ROOT, 'vendor', 'buccanet', 'design', 'logo');
const SIZES = {
  screenshot: { width: 1080, height: 1920 },
  feature: { width: 1024, height: 500 },
  icon: { width: 512, height: 512 },
};
const JPEG_QUALITY = 92;
const require = createRequire(import.meta.url);

const dataUrl = async (file, type) => `data:${type};base64,${(await readFile(file)).toString('base64')}`;

// Instrument Sans, the typeface of buccanet.com, at the three weights of the images.
async function fontFaces() {
  const folder = path.join(path.dirname(require.resolve('@fontsource/instrument-sans/package.json')), 'files');
  const face = async (weight) => {
    const url = await dataUrl(path.join(folder, `instrument-sans-latin-${weight}-normal.woff2`), 'font/woff2');
    return `@font-face{font-family:'Instrument Sans';font-weight:${weight};src:url(${url})}`;
  };
  return (await Promise.all([500, 600, 700].map(face))).join('');
}

// One image of play.html: its kind's section, its fields filled, written to `file`.
async function drawImage(page, { kind, fields, file }) {
  await page.setViewportSize(SIZES[kind]);
  await page.evaluate(({ kind, fields }) => {
    document.body.dataset.kind = kind;
    const section = document.querySelector(`.${kind}`);
    for (const [name, value] of Object.entries(fields)) {
      const element = section.querySelector(`[data-field="${name}"]`);
      if (element.tagName === 'IMG') {
        element.src = value;
      } else {
        element.textContent = value;
      }
    }
  }, { kind, fields });
  await page.waitForFunction(() => [...document.images].every((image) => !image.src || image.complete));
  await page.evaluate(() => document.fonts.ready);
  const type = file.endsWith('.png') ? 'png' : 'jpeg';
  await page.screenshot({ path: file, type, ...(type === 'jpeg' ? { quality: JPEG_QUALITY } : {}) });
}

// The screenshots of an earlier listing go first, so the folder holds as many as the listing has captions.
async function removeScreenshots(folder) {
  const names = await readdir(folder);
  const older = names.filter((name) => /^phone-\d+\.jpg$/.test(name));
  await Promise.all(older.map((name) => rm(path.join(folder, name))));
}

export async function drawListingImages(listing, files) {
  await removeScreenshots(files.folder);
  const shot = (name) => dataUrl(path.join(files.captures, `${name}.png`), 'image/png');
  const browser = await chromium.launch();
  try {
    const page = await browser.newPage();
    await page.setContent(await readFile(path.join(ROOT, 'store', 'play.html'), 'utf8'));
    await page.addStyleTag({ content: await fontFaces() });
    for (const [index, caption] of listing.screenshots.entries()) {
      const fields = { title: caption.title, text: caption.text, shot: await shot(caption.shot) };
      await drawImage(page, { kind: 'screenshot', fields, file: files.screenshot(index) });
    }
    const lockup = await dataUrl(path.join(LOGO, 'buccanet-lockup-dark.svg'), 'image/svg+xml');
    const feature = { lockup, text: listing.featureGraphic.text, shot: await shot(listing.featureGraphic.shot) };
    await drawImage(page, { kind: 'feature', fields: feature, file: files.featureGraphic });
    const icon = await dataUrl(path.join(LOGO, 'buccanet-icon.svg'), 'image/svg+xml');
    await drawImage(page, { kind: 'icon', fields: { icon }, file: files.icon });
  } finally {
    await browser.close();
  }
}
