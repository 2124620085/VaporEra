/*
 * Generates 16x16 iron, copper and grate textures for the smoke pipe and vent.
 * Run from the project root: node tools/generate_smoke_blocks.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const outDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    }
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xFF] ^ (c >>> 8);
  }
  return (c ^ 0xFFFFFFFF) >>> 0;
}

function chunk(type, data) {
  const typeBuf = Buffer.from(type, 'ascii');
  const length = Buffer.alloc(4);
  length.writeUInt32BE(data.length, 0);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(Buffer.concat([typeBuf, data])), 0);
  return Buffer.concat([length, typeBuf, data, crc]);
}

function writePng(file, width, height, pixels) {
  const raw = Buffer.alloc((width * 4 + 1) * height);
  for (let y = 0; y < height; y++) {
    const rowStart = y * (width * 4 + 1);
    raw[rowStart] = 0;
    pixels.copy(raw, rowStart + 1, y * width * 4, (y + 1) * width * 4);
  }

  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  ihdr[10] = 0;
  ihdr[11] = 0;
  ihdr[12] = 0;

  const png = Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw)),
    chunk('IEND', Buffer.alloc(0)),
  ]);

  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, png);
}

const SIZE = 16;

function makePixels() {
  return Buffer.alloc(SIZE * SIZE * 4);
}

function set(pixels, x, y, color) {
  if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
  pixels.set(color, (y * SIZE + x) * 4);
}

function rect(pixels, x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      set(pixels, xx, yy, color);
    }
  }
}

const IRON = [76, 79, 84, 255];
const IRON_DARK = [42, 44, 48, 255];
const IRON_LIGHT = [108, 112, 118, 255];
const IRON_SEAM = [60, 63, 68, 255];

const COPPER = [176, 106, 52, 255];
const COPPER_DARK = [108, 62, 30, 255];
const COPPER_LIGHT = [216, 150, 86, 255];

const GRATE_DARK = [18, 19, 21, 255];
const GRATE_BAR = [52, 55, 60, 255];
const GRATE_HIGHLIGHT = [88, 92, 98, 255];

function ironTexture() {
  const p = makePixels();
  rect(p, 0, 0, 16, 16, IRON);
  rect(p, 0, 0, 16, 1, IRON_DARK);
  rect(p, 0, 15, 16, 1, IRON_DARK);
  rect(p, 0, 0, 1, 16, IRON_DARK);
  rect(p, 15, 0, 1, 16, IRON_DARK);

  // Horizontal seams and a few plate edges.
  rect(p, 1, 5, 14, 1, IRON_SEAM);
  rect(p, 1, 11, 14, 1, IRON_SEAM);
  rect(p, 7, 1, 1, 4, IRON_SEAM);
  rect(p, 4, 6, 1, 5, IRON_SEAM);

  // Rivets.
  for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13], [7, 8], [12, 9]]) {
    set(p, x, y, IRON_LIGHT);
    set(p, x + 1, y + 1, IRON_DARK);
  }
  return p;
}

function copperTexture() {
  const p = makePixels();
  rect(p, 0, 0, 16, 16, COPPER);
  rect(p, 0, 0, 16, 1, COPPER_DARK);
  rect(p, 0, 15, 16, 1, COPPER_DARK);
  rect(p, 0, 0, 1, 16, COPPER_DARK);
  rect(p, 15, 0, 1, 16, COPPER_DARK);

  // Hammered bands.
  rect(p, 1, 3, 14, 1, COPPER_LIGHT);
  rect(p, 1, 8, 14, 1, COPPER_LIGHT);
  rect(p, 1, 12, 14, 1, COPPER_LIGHT);
  rect(p, 3, 1, 1, 6, COPPER_DARK);
  rect(p, 11, 9, 1, 6, COPPER_DARK);

  // Patina speckles.
  for (const [x, y] of [[5, 5], [10, 4], [7, 13], [12, 12], [4, 10]]) {
    set(p, x, y, COPPER_DARK);
  }
  return p;
}

function grateTexture() {
  const p = makePixels();
  rect(p, 0, 0, 16, 16, GRATE_DARK);
  rect(p, 0, 0, 16, 2, IRON_DARK);
  rect(p, 0, 14, 16, 2, IRON_DARK);
  for (let y = 2; y < 14; y += 3) {
    rect(p, 1, y, 14, 1, GRATE_BAR);
    rect(p, 1, y + 1, 14, 1, GRATE_HIGHLIGHT);
  }
  for (const x of [1, 8, 14]) {
    rect(p, x, 2, 1, 12, IRON_DARK);
  }
  return p;
}

writePng(path.join(outDir, 'smoke_iron.png'), SIZE, SIZE, ironTexture());
writePng(path.join(outDir, 'smoke_copper.png'), SIZE, SIZE, copperTexture());
writePng(path.join(outDir, 'smoke_grate.png'), SIZE, SIZE, grateTexture());
console.log('Generated smoke_iron.png, smoke_copper.png, smoke_grate.png');
