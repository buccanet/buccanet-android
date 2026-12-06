// The files of a Buccanet release checked against what Google Play takes: the icon, the feature graphic and the phone
// screenshots by their format, size and alpha channel, the bundle as a zip and the mapping as R8's. Every function
// here is pure and reads the bytes it is handed.
// Play's graphics: https://support.google.com/googleplay/android-developer/answer/9866151, read on 6 December 2026.

const MEGABYTE = 1024 * 1024;
// Each image Play takes: its formats, its size in pixels or its range, and the most bytes a file may hold.
export const IMAGE_RULES = {
  icon: { formats: ['png'], width: 512, height: 512, maxBytes: MEGABYTE },
  featureGraphic: { formats: ['jpeg', 'png'], width: 1024, height: 500, maxBytes: 15 * MEGABYTE, opaque: true },
  phoneScreenshots: { formats: ['jpeg', 'png'], minSide: 320, maxSide: 3840, maxBytes: 8 * MEGABYTE, opaque: true },
};
// A screenshot's long side is at most twice its short side.
const MAX_ASPECT = 2;

// The format, size and alpha channel of a PNG (its IHDR chunk) or a JPEG (its first start of frame), or null.
export function imageInfo(bytes) {
  if (bytes.length >= 26 && bytes.readUInt32BE(0) === 0x89504e47 && bytes.toString('ascii', 12, 16) === 'IHDR') {
    // Colour types 4 and 6 carry alpha.
    const colourType = bytes[25];
    const alpha = colourType === 4 || colourType === 6;
    return { format: 'png', width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20), alpha };
  }
  if (bytes.length >= 4 && bytes[0] === 0xff && bytes[1] === 0xd8) {
    return jpegInfo(bytes);
  }
  return null;
}

// The start of frame markers C0 to CF, without C4 (Huffman tables), C8 (reserved) and CC (arithmetic coding).
const isStartOfFrame = (marker) => marker >= 0xc0 && marker <= 0xcf && ![0xc4, 0xc8, 0xcc].includes(marker);

function jpegInfo(bytes) {
  let offset = 2;
  while (offset + 9 < bytes.length && bytes[offset] === 0xff) {
    const marker = bytes[offset + 1];
    if (isStartOfFrame(marker)) {
      return { format: 'jpeg', width: bytes.readUInt16BE(offset + 7), height: bytes.readUInt16BE(offset + 5) };
    }
    offset += 2 + bytes.readUInt16BE(offset + 2);
  }
  return null;
}

function sizeErrors(name, rule, { width, height }) {
  if (rule.width) {
    return width === rule.width && height === rule.height
      ? []
      : [`${name} is ${width}x${height}, Play takes ${rule.width}x${rule.height}`];
  }
  const [short, long] = [Math.min(width, height), Math.max(width, height)];
  const errors = [];
  if (short < rule.minSide || long > rule.maxSide) {
    errors.push(`${name} is ${width}x${height}, Play takes sides of ${rule.minSide} to ${rule.maxSide} pixels`);
  }
  if (long > short * MAX_ASPECT) {
    errors.push(`${name} is ${width}x${height}, whose long side passes twice its short side`);
  }
  return errors;
}

// Every problem with one image of the listing, given its kind (a key of IMAGE_RULES) and its bytes.
export function imageErrors(kind, name, bytes) {
  const rule = IMAGE_RULES[kind];
  const info = imageInfo(bytes);
  if (!info) {
    return [`${name} is neither a PNG nor a JPEG`];
  }
  const errors = [];
  if (!rule.formats.includes(info.format)) {
    errors.push(`${name} is a ${info.format}, Play takes ${rule.formats.join(' or ')}`);
  }
  if (rule.opaque && info.alpha) {
    errors.push(`${name} has an alpha channel, which Play refuses here`);
  }
  if (bytes.length > rule.maxBytes) {
    errors.push(`${name} holds ${bytes.length} bytes, more than Play's ${rule.maxBytes}`);
  }
  return [...errors, ...sizeErrors(name, rule, info)];
}

// An Android App Bundle is a zip, which starts with a local file header.
export function bundleErrors(name, bytes) {
  return bytes.length > 4 && bytes.readUInt32LE(0) === 0x04034b50 ? [] : [`${name} is not an Android App Bundle`];
}

// R8 opens its mapping with the comment that names it as the compiler.
export function mappingErrors(name, bytes) {
  return bytes.toString('utf8', 0, 64).startsWith('# compiler: R8') ? [] : [`${name} is not a mapping of R8`];
}
