/*
 * Generates the high-pressure gas cylinder item and block textures (16x16).
 * Run from the project root: node tools/generate_gas_cylinder_texture.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');
const blockDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xFF] ^ (c >>> 8);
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
  const png = Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw)),
    chunk('IEND', Buffer.alloc(0)),
  ]);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, png);
}

const pixels = Buffer.alloc(16 * 16 * 4);
const set = (x, y, c) => {
  if (x < 0 || x >= 16 || y < 0 || y >= 16) return;
  pixels.set(c, (y * 16 + x) * 4);
};
const rect = (x, y, w, h, c) => {
  for (let yy = y; yy < y + h; yy++) for (let xx = x; xx < x + w; xx++) set(xx, yy, c);
};

const CLEAR = [0, 0, 0, 0];
const OUTLINE = [32, 36, 40, 255];
const STEEL = [96, 122, 130, 255];
const STEEL_LIGHT = [156, 186, 192, 255];
const STEEL_DARK = [58, 78, 86, 255];
const COPPER = [182, 112, 62, 255];
const COPPER_LIGHT = [224, 156, 96, 255];
const BRASS = [214, 174, 78, 255];
const BRASS_DARK = [136, 100, 36, 255];

// Tank silhouette with a valve and two copper bands.
rect(5, 4, 6, 9, OUTLINE);
rect(4, 5, 8, 7, OUTLINE);
rect(6, 3, 4, 1, OUTLINE);
rect(7, 1, 2, 2, OUTLINE);

rect(5, 4, 6, 9, STEEL);
rect(5, 4, 2, 9, STEEL_LIGHT);
rect(9, 4, 2, 9, STEEL_DARK);
rect(4, 5, 1, 7, STEEL);
rect(11, 5, 1, 7, STEEL_DARK);

rect(5, 6, 6, 1, COPPER);
rect(5, 6, 2, 1, COPPER_LIGHT);
rect(5, 10, 6, 1, COPPER);
rect(5, 10, 2, 1, COPPER_LIGHT);

rect(6, 3, 4, 1, BRASS);
rect(7, 1, 2, 2, BRASS);
set(7, 1, BRASS_DARK);
set(8, 2, BRASS_DARK);

// Small gauge dot on the tank body.
set(6, 8, STEEL_LIGHT);
set(7, 8, OUTLINE);

writePng(path.join(itemDir, 'gas_cylinder.png'), 16, 16, pixels);
writePng(path.join(blockDir, 'gas_cylinder.png'), 16, 16, pixels);
console.log('Wrote gas_cylinder.png (item + block)');
