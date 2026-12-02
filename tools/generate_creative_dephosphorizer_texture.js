/*
 * Generates the 16x16 creative dephosphorizer icon.
 * Run from the project root: node tools/generate_creative_dephosphorizer_texture.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const outFile = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item',
  'creative_dephosphorizer.png');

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

const W = 16;
const H = 16;
const pixels = Buffer.alloc(W * H * 4);

function set(x, y, color) {
  if (x < 0 || y < 0 || x >= W || y >= H) return;
  const i = (y * W + x) * 4;
  pixels[i] = color[0];
  pixels[i + 1] = color[1];
  pixels[i + 2] = color[2];
  pixels[i + 3] = color[3] === undefined ? 255 : color[3];
}

function rect(x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      set(xx, yy, color);
    }
  }
}

const DARK = [24, 66, 82, 255];
const SHADOW = [42, 104, 122, 255];
const CYAN = [90, 190, 210, 255];
const LIGHT = [180, 240, 250, 255];
const WHITE = [245, 255, 255, 255];

// Powder pile: a broad base narrowing toward the top.
const rows = [
  [9, 12, 3],
  [8, 13, 4],
  [7, 14, 6],
  [6, 14, 8],
  [6, 14, 9],
  [7, 13, 7],
];
for (let r = 0; r < rows.length; r++) {
  const [x, w, h] = rows[r];
  const y = 10 + r;
  rect(x, y, w, Math.min(h, 2), r < 2 ? LIGHT : CYAN);
  rect(x, y + 1, w, 1, r < 2 ? CYAN : SHADOW);
  set(x, y, DARK);
  set(x + w - 1, y, DARK);
}
rect(5, 15, 7, 1, DARK);

// Sparkles that read as "creative/test".
set(4, 4, WHITE);
set(5, 4, WHITE);
set(4, 5, WHITE);
set(11, 3, LIGHT);
set(11, 4, WHITE);
set(12, 4, LIGHT);
set(3, 9, LIGHT);
set(13, 8, WHITE);

const raw = Buffer.alloc((W * 4 + 1) * H);
for (let y = 0; y < H; y++) {
  const rowStart = y * (W * 4 + 1);
  raw[rowStart] = 0;
  pixels.copy(raw, rowStart + 1, y * W * 4, (y + 1) * W * 4);
}

const ihdr = Buffer.alloc(13);
ihdr.writeUInt32BE(W, 0);
ihdr.writeUInt32BE(H, 4);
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

fs.mkdirSync(path.dirname(outFile), { recursive: true });
fs.writeFileSync(outFile, png);
console.log('Wrote', outFile);
