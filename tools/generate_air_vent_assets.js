/*
 * Generates the air vent block textures and the leather respirator item icon.
 * Run from the project root: node tools/generate_air_vent_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const blockDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');
const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');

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

function frame(pixels, color) {
  rect(pixels, 0, 0, 16, 1, color);
  rect(pixels, 0, 15, 16, 1, color);
  rect(pixels, 0, 0, 1, 16, color);
  rect(pixels, 15, 0, 1, 16, color);
}

const IRON = [72, 82, 90, 255];
const IRON_DARK = [38, 46, 52, 255];
const IRON_LIGHT = [120, 134, 144, 255];
const IRON_SEAM = [54, 64, 72, 255];

const COPPER = [166, 98, 56, 255];
const COPPER_DARK = [96, 52, 30, 255];
const COPPER_LIGHT = [206, 140, 84, 255];
const PATINA = [74, 142, 130, 255];
const PATINA_LIGHT = [104, 176, 160, 255];

const GRATE_BG = [18, 22, 26, 255];
const GRATE_BAR = [78, 90, 100, 255];
const GRATE_HI = [116, 132, 144, 255];

const ACTIVE_BG = [10, 34, 44, 255];
const ACTIVE_BAR = [66, 154, 184, 255];
const ACTIVE_HI = [132, 224, 246, 255];

const LEATHER = [122, 84, 54, 255];
const LEATHER_DARK = [82, 54, 34, 255];
const LEATHER_LIGHT = [164, 118, 78, 255];
const STRAP = [92, 66, 44, 255];
const BRASS = [188, 146, 74, 255];
const BRASS_DARK = [120, 88, 42, 255];
const BRASS_LIGHT = [224, 184, 106, 255];
const AIR_BLUE = [48, 104, 132, 255];
const AIR_BLUE_DARK = [30, 68, 88, 255];
const AIR_BLUE_LIGHT = [92, 168, 196, 255];

function ironTexture() {
  const p = makePixels();
  rect(p, 0, 0, 16, 16, IRON);
  frame(p, IRON_DARK);
  rect(p, 1, 5, 14, 1, IRON_SEAM);
  rect(p, 1, 11, 14, 1, IRON_SEAM);
  rect(p, 7, 1, 1, 4, IRON_SEAM);
  rect(p, 8, 6, 1, 5, IRON_SEAM);
  for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13], [7, 8], [11, 9]]) {
    set(p, x, y, IRON_LIGHT);
    set(p, x + 1, y + 1, IRON_DARK);
  }
  return p;
}

function copperTexture() {
  const p = makePixels();
  rect(p, 0, 0, 16, 16, COPPER);
  frame(p, COPPER_DARK);
  rect(p, 1, 5, 14, 1, COPPER_DARK);
  rect(p, 1, 11, 14, 1, COPPER_DARK);
  rect(p, 4, 1, 1, 14, COPPER_DARK);
  rect(p, 11, 1, 1, 14, COPPER_DARK);
  // Verdigris spots give the fresh-air vent a distinct look from the smoke vent.
  for (const [x, y] of [[2, 2], [3, 3], [12, 2], [13, 3], [2, 12], [3, 13], [12, 12], [13, 13]]) {
    set(p, x, y, PATINA);
  }
  for (const [x, y] of [[6, 3], [7, 4], [9, 12], [10, 13]]) {
    set(p, x, y, PATINA_LIGHT);
  }
  set(p, 7, 7, COPPER_LIGHT);
  set(p, 8, 8, COPPER_DARK);
  return p;
}

function grateTexture(active) {
  const p = makePixels();
  const bg = active ? ACTIVE_BG : GRATE_BG;
  const bar = active ? ACTIVE_BAR : GRATE_BAR;
  const hi = active ? ACTIVE_HI : GRATE_HI;
  rect(p, 0, 0, 16, 16, bg);
  frame(p, active ? ACTIVE_BAR : GRATE_BAR);
  for (let x = 2; x < 15; x += 4) {
    rect(p, x, 2, 2, 12, bar);
    rect(p, x, 2, 1, 12, hi);
  }
  rect(p, 0, 0, 16, 1, hi);
  return p;
}

function respiratorTexture() {
  const p = makePixels();
  // Thicker side straps so they read as leather, not wire.
  rect(p, 1, 6, 3, 2, STRAP);
  set(p, 0, 6, STRAP);
  rect(p, 12, 6, 3, 2, STRAP);
  set(p, 15, 6, STRAP);

  // Rounded leather mask body with a chin shadow.
  rect(p, 5, 4, 6, 1, LEATHER);
  rect(p, 4, 5, 8, 6, LEATHER);
  rect(p, 5, 11, 6, 1, LEATHER);
  rect(p, 6, 12, 4, 1, LEATHER_DARK);
  rect(p, 4, 5, 1, 6, LEATHER_DARK);
  rect(p, 11, 5, 1, 6, LEATHER_DARK);
  rect(p, 5, 6, 6, 1, LEATHER_LIGHT);
  rect(p, 5, 10, 6, 1, LEATHER_DARK);
  // Nose/chin shading hint in the middle of the face.
  set(p, 7, 5, LEATHER_DARK);
  set(p, 8, 5, LEATHER_DARK);

  // Brass filter, slightly offset to the lower left of the face.
  rect(p, 5, 7, 4, 4, BRASS);
  set(p, 5, 7, BRASS_DARK);
  set(p, 8, 10, BRASS_DARK);
  rect(p, 6, 8, 2, 1, BRASS_DARK);
  set(p, 6, 9, BRASS_LIGHT);

  // Short tube into a small blue-grey air bladder.
  rect(p, 9, 9, 2, 1, AIR_BLUE_DARK);
  rect(p, 10, 9, 4, 4, AIR_BLUE);
  set(p, 10, 9, AIR_BLUE_DARK);
  set(p, 13, 12, AIR_BLUE_DARK);
  rect(p, 10, 10, 3, 1, AIR_BLUE_LIGHT);
  set(p, 10, 12, AIR_BLUE_LIGHT);
  return p;
}

writePng(path.join(blockDir, 'air_vent_iron.png'), SIZE, SIZE, ironTexture());
writePng(path.join(blockDir, 'air_vent_copper.png'), SIZE, SIZE, copperTexture());
writePng(path.join(blockDir, 'air_vent_grate.png'), SIZE, SIZE, grateTexture(false));
writePng(path.join(blockDir, 'air_vent_grate_active.png'), SIZE, SIZE, grateTexture(true));
writePng(path.join(itemDir, 'respirator.png'), SIZE, SIZE, respiratorTexture());

console.log('Generated air vent textures and respirator icon.');
