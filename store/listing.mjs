// The Buccanet listing and release as Google Play takes them: the files of store/build/play and the texts of
// store/listing.json, checked against Play's limits and the owner's writing rules before anything is sent. Every
// function here is pure; store/upload.mjs reads the files and prints what these return.
// Play's text limits: https://support.google.com/googleplay/android-developer/answer/9859152, read on 6 December 2026.

import path from 'node:path';

export const TEXT_LIMITS = { title: 30, shortDescription: 80, fullDescription: 4000, releaseNotes: 500 };
export const SCREENSHOT_COUNT = { min: 2, max: 8 };

// The files of a release in store/build/play, which git ignores. The mapping is R8's, from the bundle's build.
export function playFiles(root, version) {
  const folder = path.join(root, 'store', 'build', 'play');
  return {
    folder,
    captures: path.join(folder, 'captures'),
    bundle: path.join(folder, `buccanet-${version}.aab`),
    mapping: path.join(folder, `buccanet-${version}-mapping.txt`),
    icon: path.join(folder, 'icon-512.png'),
    featureGraphic: path.join(folder, 'feature-graphic.jpg'),
    screenshot: (index) => path.join(folder, `phone-${index + 1}.jpg`),
  };
}

// Play counts characters, so a letter outside the Basic Multilingual Plane counts once.
const length = (text) => [...text].length;

// The owner's writing rules ban the em dash, the en dash, the double hyphen and a hyphen with a space beside it.
const DASH = /[–—]|--|\s-|-\s/;
const HTML_TAG = /<\/?[a-z][^>]*>/i;
const EMAIL = /^[^\s@]+@[^\s@]+\.[a-z]{2,}$/i;

function textErrors(name, text, limit) {
  if (typeof text !== 'string' || text.trim() === '') {
    return [`${name} is empty`];
  }
  const errors = [];
  if (length(text) > limit) {
    errors.push(`${name} has ${length(text)} characters, more than Play's ${limit}`);
  }
  if (DASH.test(text)) {
    errors.push(`${name} holds a dash between words`);
  }
  if (HTML_TAG.test(text)) {
    errors.push(`${name} holds an HTML tag`);
  }
  return errors;
}

function httpsErrors(name, address) {
  try {
    return new URL(address).protocol === 'https:' ? [] : [`${name} is not an https address`];
  } catch {
    return [`${name} is not an address`];
  }
}

function captionErrors(screenshots) {
  if (!Array.isArray(screenshots)) {
    return ['screenshots is not a list'];
  }
  const errors = [];
  if (screenshots.length < SCREENSHOT_COUNT.min || screenshots.length > SCREENSHOT_COUNT.max) {
    errors.push(`screenshots has ${screenshots.length} entries, Play takes ${SCREENSHOT_COUNT.min} to `
      + `${SCREENSHOT_COUNT.max}`);
  }
  screenshots.forEach((caption, index) => {
    errors.push(...textErrors(`screenshots[${index}].title`, caption.title, Infinity));
    errors.push(...textErrors(`screenshots[${index}].text`, caption.text, Infinity));
  });
  return errors;
}

// Every problem with the texts of the listing for the release of `version`, or none.
export function listingErrors(listing, version) {
  const notes = listing.releaseNotes?.[version];
  return [
    ...textErrors('title', listing.title, TEXT_LIMITS.title),
    ...textErrors('shortDescription', listing.shortDescription, TEXT_LIMITS.shortDescription),
    ...textErrors('fullDescription', listing.fullDescription, TEXT_LIMITS.fullDescription),
    ...(notes === undefined
      ? [`releaseNotes has no notes for ${version}`]
      : textErrors(`releaseNotes ${version}`, notes, TEXT_LIMITS.releaseNotes)),
    ...(EMAIL.test(listing.contactEmail ?? '') ? [] : ['contactEmail is not an email address']),
    ...httpsErrors('website', listing.website),
    ...httpsErrors('privacyPolicy', listing.privacyPolicy),
    ...captionErrors(listing.screenshots),
    ...textErrors('featureGraphic.text', listing.featureGraphic?.text, Infinity),
  ];
}
